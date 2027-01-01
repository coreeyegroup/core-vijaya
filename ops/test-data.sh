#!/usr/bin/env bash
# Test patients for practice, in the same system and apart from the real ones (ADR-0023).
#   test-data         test logins (T10001 ...) if missing, and one day of test patients (TEST000001 ...); once a day
#   test-data clear   delete all test patients, visits and bills; real ones cannot be reached; test logins stay
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
case "${1:-}" in
  "") command=test-data ;;
  clear)
    if [ "${2:-}" != -y ]; then
      read -r -p "Delete ALL test patients with their visits and bills? Real patients stay. [y/N] " a; [[ "$a" =~ ^[Yy]$ ]] || { echo "Nothing changed."; exit 0; }
    fi
    command=test-data-clear ;;
  *) echo "usage: $CN_INSTANCE test-data [clear]" >&2; exit 2 ;;
esac
out="$CN_SECRETS/onboarding"; mkdir -p "$out"; chmod 700 "$out"
log="$(mktemp)"; trap 'rm -f "$log"' EXIT
ok=0
"$CN_REPO/ops/cn" run --rm --no-deps -e "CORE_VIJAYA_COMMAND=$command" -e SPRING_MAIN_WEB_APPLICATION_TYPE=none -e CORE_VIJAYA_OUTPUT_DIR=/out \
  -e LOGGING_LEVEL_ROOT=WARN -v "$out:/out" backend </dev/null >"$log" 2>&1 || ok=$?
# One readable line from the program's log; the whole log if it has none.
grep -oE '(Test day ready: [^"]*|Test patients deleted: [^"]*|Command test-data[a-z-]* failed: [^"]*)' "$log" | head -1 || tail -20 "$log"
if [ "$ok" = 0 ] && [ "$command" = test-data ] && compgen -G "$out/test-logins-*.txt" >/dev/null; then echo "Test logins: $CN_INSTANCE logins"; fi
exit "$ok"
