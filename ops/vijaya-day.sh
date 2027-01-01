#!/usr/bin/env bash
# One working day of synthetic patients at both Vijaya branches, for trying the screens.
# Once a day, on a day without visits. Only when CORE_VIJAYA_ENVIRONMENT=demo.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
[ "$CORE_VIJAYA_ENVIRONMENT" = demo ] || { echo "refused: CORE_VIJAYA_ENVIRONMENT is '$CORE_VIJAYA_ENVIRONMENT', not demo" >&2; exit 1; }
log="$(mktemp)"; trap 'rm -f "$log"' EXIT
ok=0
"$CN_REPO/ops/cn" run --rm --no-deps -e CORE_VIJAYA_COMMAND=vijaya-day -e SPRING_MAIN_WEB_APPLICATION_TYPE=none \
  -e LOGGING_LEVEL_ROOT=WARN backend </dev/null >"$log" 2>&1 || ok=$?
# One readable line from the program's log; the whole log if it has none.
grep -oE '(Sample day ready: [^"]*|Command vijaya-day failed: [^"]*)' "$log" | head -1 || tail -20 "$log"
exit "$ok"
