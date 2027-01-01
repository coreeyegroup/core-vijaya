#!/usr/bin/env bash
# Creates the Vijaya Eye Clinic organisation (ADR-0017): branches Vijayanagar and Nagadevanahalli, departments,
# positions and roles. Safe to run again: it adds only what is missing, for example after an update, and never
# gives back access that was switched off.
# The first three logins come from config/organisation.env (ops/first-people.sh). For test logins: ops/test-data.sh.
# An installation that still holds only sample data (CORE_VIJAYA_ENVIRONMENT=demo) gets its sample logins and prices.
# One-time passwords go to secrets/onboarding/ (owner-only); nothing is printed.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
out="$CN_SECRETS/onboarding"; mkdir -p "$out"; chmod 700 "$out"
CN_ENV_OPTIONS=(); if cn_live && [ -f "$CN_CONFIG_DIR/organisation.env" ]; then cn_env_options "$CN_CONFIG_DIR/organisation.env"; fi
log="$(mktemp)"; trap 'rm -f "$log"' EXIT
ok=0
"$CN_REPO/ops/cn" run --rm --no-deps "${CN_ENV_OPTIONS[@]}" \
  -e CORE_VIJAYA_COMMAND=vijaya-setup -e SPRING_MAIN_WEB_APPLICATION_TYPE=none -e CORE_VIJAYA_OUTPUT_DIR=/out \
  -e LOGGING_LEVEL_ROOT=WARN -v "$out:/out" backend </dev/null >"$log" 2>&1 || ok=$?
if [ "$ok" -ne 0 ]; then grep -oE 'Command vijaya-setup failed: [^"]*' "$log" | head -1 || tail -20 "$log"; exit "$ok"; fi
grep -oE 'Vijaya Eye Clinic: [^"]*' "$log" | head -1 | sed 's/^/  /' || true
echo "  setup complete"
