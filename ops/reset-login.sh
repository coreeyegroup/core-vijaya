#!/usr/bin/env bash
# New one-time password and new authenticator for one login id, for people nobody on the screen may reset
# (developer, owner), or when everybody is locked out. Recorded in the audit trail.
# The password goes to a file only you can read; it is not printed.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
[[ "${1:-}" =~ ^[A-Za-z0-9._-]{2,60}$ ]] || { echo "usage: core-vijaya reset-login <login id, for example E10001>" >&2; exit 2; }
out="$CN_SECRETS/onboarding"; mkdir -p "$out"; chmod 700 "$out"
log="$(mktemp)"; trap 'rm -f "$log"' EXIT
ok=0
"$CN_REPO/ops/cn" run --rm --no-deps -e CORE_VIJAYA_COMMAND=login-reset -e "CORE_VIJAYA_LOGIN=$1" -e CORE_VIJAYA_OUTPUT_DIR=/out \
  -e SPRING_MAIN_WEB_APPLICATION_TYPE=none -e LOGGING_LEVEL_ROOT=WARN -v "$out:/out" backend </dev/null >"$log" 2>&1 || ok=$?
if [ "$ok" -ne 0 ]; then
  grep -oE 'Command login-reset failed: [^"]*' "$log" | head -1 || tail -20 "$log"
  exit "$ok"
fi
file="$(ls -1t "$out"/login-reset-*.txt | head -1)"
echo "Login $1 reset. See the one-time password with:"
echo "  cat $file"
echo "Delete the file after the first sign-in:"
echo "  rm $file"
