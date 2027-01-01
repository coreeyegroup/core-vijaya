#!/usr/bin/env bash
# REPLACES the data of this installation with a backup. Makes a safety backup first.
#   restore                 the newest backup on this server
#   restore <backup folder> another one (see: ls backups, or offsite fetch)
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
cn="$CN_REPO/ops/cn"
dir="${1:-$(cn_latest_backup)}"; dir="${dir%/}"
[ -n "$dir" ] && [ -f "$dir/SHA256SUMS" ] || { echo "no complete backup at '${dir:-$CN_BACKUPS}'" >&2; exit 1; }
dir="$(readlink -f "$dir")"
( cd "$dir" && sha256sum --quiet -c SHA256SUMS ) || { echo "this backup is damaged; choose another one" >&2; exit 1; }
from="$(sed -n 's/^ENVIRONMENT=//p' "$dir/about.txt" 2>/dev/null || true)"
echo "Backup:  $(basename "$dir") (UTC)"; sed 's/^/  /' "$dir/about.txt" 2>/dev/null || true
echo "Into:    $(cn_kind), $CORE_VIJAYA_PUBLIC_BASE_URL"
echo "Now:     $(cn_sql core_vijaya 'select count(*) from patient.patient' 2>/dev/null || echo '?') patients, $(cn_sql core_vijaya 'select count(*) from billing.bill' 2>/dev/null || echo '?') bills"
if [ -n "$from" ] && [ "$from" != "$CORE_VIJAYA_ENVIRONMENT" ]; then
  echo "STOPPED: this backup holds only sample data ('$from') and this system has real patients ('$CORE_VIJAYA_ENVIRONMENT'), or the other way round. They are never mixed." >&2; exit 1
fi
echo "Everything entered after this backup will be gone from the screens (a safety backup of it is made now)."
printf 'Type RESTORE to continue: '; read -r answer
[ "$answer" = RESTORE ] || { echo "Nothing changed."; exit 1; }
mkdir -p "$CN_STATE"; touch "$CN_STATE/maintenance"; trap 'rm -f "$CN_STATE/maintenance"' EXIT
if [ "${CORE_VIJAYA_SKIP_SAFETY_BACKUP:-}" != 1 ]; then
  CORE_VIJAYA_LOCAL_ONLY=1 "$CN_REPO/ops/backup.sh" || { echo "The safety backup failed; nothing was changed. If the database is broken and you accept that: CORE_VIJAYA_SKIP_SAFETY_BACKUP=1 $CN_INSTANCE restore $dir" >&2; exit 1; }
fi
"$cn" stop gateway backend keycloak
"$cn" exec -T postgres psql -v ON_ERROR_STOP=1 -q -U postgres -d postgres <<'SQL'
DROP DATABASE IF EXISTS core_vijaya WITH (FORCE);
DROP DATABASE IF EXISTS keycloak WITH (FORCE);
CREATE DATABASE core_vijaya OWNER core_vijaya_owner ENCODING 'UTF8' TEMPLATE template0;
CREATE DATABASE keycloak  OWNER keycloak        ENCODING 'UTF8' TEMPLATE template0;
REVOKE ALL ON DATABASE core_vijaya FROM PUBLIC;
REVOKE ALL ON DATABASE keycloak  FROM PUBLIC;
GRANT CONNECT ON DATABASE core_vijaya TO core_vijaya_app;
SQL
for db in core_vijaya keycloak; do
  "$cn" exec -T postgres pg_restore -U postgres --exit-on-error --dbname="$db" < "$dir/$db.dump"; cn_log "restored $db"
done
# The backup may come from another address (moved server, new domain) or another set of keys.
"$CN_REPO/ops/change-address.sh" --database-only
"$cn" up -d --wait --wait-timeout 420
echo "Restored: $(cn_sql core_vijaya 'select count(*) from patient.patient') patients, $(cn_sql core_vijaya 'select count(*) from billing.bill') bills. Everybody signs in again."
