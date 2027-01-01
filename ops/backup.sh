#!/usr/bin/env bash
# Logical backup of both databases plus role definitions (no passwords), and the encrypted copy
# outside this server if it is set up (ops/offsite.sh).
# Output: backups/<UTC timestamp>/ (dir 700, files 600), 14-day retention on this server.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
umask 077
ts="$(date -u +%Y%m%dT%H%M%SZ)"; dir="$CN_BACKUPS/$ts"
mkdir -p "$dir"; chmod 700 "$CN_BACKUPS" "$dir"
# A backup that stopped half-way must never look like a good one.
trap 'if [ $? -ne 0 ] && [ ! -f "$dir/SHA256SUMS" ]; then rm -rf "$dir"; cn_log "BACKUP FAILED"; fi' EXIT
cn="$CN_REPO/ops/cn"
for db in core_vijaya keycloak; do
  "$cn" exec -T postgres pg_dump -U postgres --format=custom --compress=6 --dbname="$db" > "$dir/$db.dump"
  cn_log "dumped $db ($(du -h "$dir/$db.dump" | cut -f1))"
done
"$cn" exec -T postgres pg_dumpall -U postgres --roles-only --no-role-passwords > "$dir/roles.sql"
cn_sql postgres "select version()" > "$dir/server-version.txt"
{ echo "INSTANCE=$CN_INSTANCE"; echo "ENVIRONMENT=$CORE_VIJAYA_ENVIRONMENT"; echo "ADDRESS=$CORE_VIJAYA_PUBLIC_BASE_URL"
  echo "VERSION=$(git -C "$CN_REPO" rev-parse HEAD)"
  echo "PATIENTS=$(cn_sql core_vijaya 'select count(*) from patient.patient')"; echo "BILLS=$(cn_sql core_vijaya 'select count(*) from billing.bill')"
  echo "LOGINS=$(cn_sql core_vijaya 'select count(*) from iam.user_account')"; } > "$dir/about.txt"
( cd "$dir" && sha256sum ./*.dump roles.sql server-version.txt about.txt > SHA256SUMS )
chmod 600 "$dir"/*
find "$CN_BACKUPS" -mindepth 1 -maxdepth 1 -type d -name '20*Z' -mtime +14 -print -exec rm -rf {} + | sed 's/^/removed old backup: /'
cn_mark backup-ok
cn_log "backup complete: $dir"
# Before an update or a restore only the local copy is made; the nightly run copies outside.
if [ -f "$CN_SECRETS/offsite.env" ] && [ -z "${CORE_VIJAYA_LOCAL_ONLY:-}" ]; then
  "$CN_REPO/ops/offsite.sh" run || { cn_log "the backup on this server is good, but the copy outside FAILED"; exit 3; }
fi
