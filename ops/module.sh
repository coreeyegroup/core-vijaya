#!/usr/bin/env bash
# Optional modules (ADR-0025): pharmacy, optical, optical-lab, laboratory, imaging, insurance, messages.
#   module                  what is switched on
#   module pharmacy on      licence, department, jobs, store and roles at both branches
#   module pharmacy off     nobody can use it; what was written stays
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
names="pharmacy optical optical-lab laboratory imaging insurance messages"
if [ $# = 0 ]; then
  on="$(cn_sql core_vijaya "select string_agg(module_code, ' ') from org.tenant_module m join org.tenant t on t.id = m.tenant_id where t.code = 'vijaya'")"
  for n in $names; do
    case "$n" in optical-lab) c=OPTICAL_LAB ;; imaging) c=RADIOLOGY ;; *) c="${n^^}" ;; esac
    if [[ " $on " == *" $c "* ]]; then echo "  on   $n"; else echo "  off  $n"; fi
  done
  echo "Switch: $CN_INSTANCE module <name> on"; exit 0
fi
if [[ " $names " != *" $1 "* ]] || [[ "${2:-}" != on && "${2:-}" != off ]]; then echo "usage: $CN_INSTANCE module <${names// /|}> <on|off>" >&2; exit 2; fi
log="$(mktemp)"; trap 'rm -f "$log"' EXIT; ok=0
"$CN_REPO/ops/cn" run --rm --no-deps -e CORE_VIJAYA_COMMAND=module -e "CORE_VIJAYA_MODULE=$1" -e "CORE_VIJAYA_MODULE_STATE=$2" -e SPRING_MAIN_WEB_APPLICATION_TYPE=none \
  -e LOGGING_LEVEL_ROOT=WARN backend </dev/null >"$log" 2>&1 || ok=$?
grep -oE '(Modules switched on: [^"]*|Command module failed: [^"]*)' "$log" | head -1 || tail -20 "$log"
if [ "$ok" = 0 ] && [ "$2" = on ]; then echo "Everybody who should use it: sign out and in again. Give the new jobs under Staff and access."; fi
exit "$ok"
