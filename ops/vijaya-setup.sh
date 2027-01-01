#!/usr/bin/env bash
# Creates the Vijaya Eye Clinic organisation (ADR-0017): branches Vijayanagar and Nagadevanahalli,
# departments, positions, roles, sample price lists and SAMPLE logins. Separate from the demonstration
# group, which is not changed. Safe to run again: it adds only what is missing and never gives back
# access that was switched off. Only when CORE_VIJAYA_ENVIRONMENT=demo; no real patients or staff.
# One-time passwords go to ~/core-vijaya/secrets/onboarding/ (owner-only); nothing is printed.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
[ "$CORE_VIJAYA_ENVIRONMENT" = demo ] || { echo "refused: CORE_VIJAYA_ENVIRONMENT is '$CORE_VIJAYA_ENVIRONMENT', not demo" >&2; exit 1; }
out="$CN_SECRETS/onboarding"; mkdir -p "$out"; chmod 700 "$out"
"$CN_REPO/ops/cn" run --rm --no-deps \
  -e CORE_VIJAYA_COMMAND=vijaya-setup -e SPRING_MAIN_WEB_APPLICATION_TYPE=none -e CORE_VIJAYA_OUTPUT_DIR=/out \
  -e LOGGING_LEVEL_ROOT=WARN -v "$out:/out" backend
echo "Vijaya Eye Clinic setup complete. Login file(s):"; ls -1 "$out" | grep '^vijaya-logins' | sed 's/^/  /'
