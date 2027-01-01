#!/usr/bin/env bash
# Creates a tenant and its two first administrators (ADR-0009). Reads
# ~/core-vijaya/config/bootstrap.env (see deploy/config/bootstrap.env.example).
# Refuses if the tenant exists. One-time passwords go to ~/core-vijaya/secrets/onboarding/.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cfg="$CN_CONFIG_DIR/bootstrap.env"
[ -f "$cfg" ] || { echo "missing $cfg (copy deploy/config/bootstrap.env.example and fill it in)" >&2; exit 1; }
cn_env_options "$cfg"
out="$CN_SECRETS/onboarding"; mkdir -p "$out"; chmod 700 "$out"
"$CN_REPO/ops/cn" run --rm --no-deps "${CN_ENV_OPTIONS[@]}" \
  -e CORE_VIJAYA_COMMAND=bootstrap -e SPRING_MAIN_WEB_APPLICATION_TYPE=none -e CORE_VIJAYA_OUTPUT_DIR=/out \
  -v "$out:/out" backend
echo "credentials file(s):"; ls -1 "$out" | sed 's/^/  /'
