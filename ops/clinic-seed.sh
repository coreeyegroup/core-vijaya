#!/usr/bin/env bash
# Adds the synthetic Vijaya Eye Clinic to the demonstration tenant: six departments,
# two positions each, twelve logins, a price list and a day of synthetic patients.
# Runs once, after ops/demo-seed.sh, only when CORE_VIJAYA_ENVIRONMENT=demo.
# One-time login passwords go to ~/core-vijaya/secrets/onboarding/ (owner-only); nothing is printed.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
[ "$CORE_VIJAYA_ENVIRONMENT" = demo ] || { echo "refused: CORE_VIJAYA_ENVIRONMENT is '$CORE_VIJAYA_ENVIRONMENT', not demo" >&2; exit 1; }
out="$CN_SECRETS/onboarding"; mkdir -p "$out"; chmod 700 "$out"
"$CN_REPO/ops/cn" run --rm --no-deps \
  -e CORE_VIJAYA_COMMAND=clinic-seed -e SPRING_MAIN_WEB_APPLICATION_TYPE=none -e CORE_VIJAYA_OUTPUT_DIR=/out \
  -v "$out:/out" backend
echo "credentials file(s):"; ls -1 "$out" | sed 's/^/  /'
