#!/usr/bin/env bash
# One working day of synthetic patients at both Vijaya branches, for trying the screens.
# Once a day, on a day without visits. Only when CORE_VIJAYA_ENVIRONMENT=demo.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
[ "$CORE_VIJAYA_ENVIRONMENT" = demo ] || { echo "refused: CORE_VIJAYA_ENVIRONMENT is '$CORE_VIJAYA_ENVIRONMENT', not demo" >&2; exit 1; }
"$CN_REPO/ops/cn" run --rm --no-deps -e CORE_VIJAYA_COMMAND=vijaya-day -e SPRING_MAIN_WEB_APPLICATION_TYPE=none \
  -e LOGGING_LEVEL_ROOT=WARN backend </dev/null 2>&1 | { grep -E '"message"' || true; } | sed -E 's/.*"message":"([^"]*)".*/  \1/'
