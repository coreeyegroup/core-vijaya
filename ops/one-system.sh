#!/usr/bin/env bash
# Makes ONE system out of the earlier test system and live system (ADR-0023): one name, one address, one update.
# The result is this installation with the organisation of the live system: its logins, staff, settings and patients
# stay. Without a live system a new, empty organisation is set up here. The sample data of the test system goes away;
# a backup of both is made first. If a step fails, everything is put back.
# CORE_VIJAYA_DEFAULTS=1 asks nothing.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
say() { printf '\n==> %s\n' "$*"; }
cn="$CN_REPO/ops/cn"; OLD="$CN_ROOT-live"; O="$OLD/repo/ops"; KEEP="$CN_ROOT/previous-live-system"
umask 077
take=0; if [ -f "$OLD/state/organisation-ready" ] && [ -x "$O/cn" ]; then take=1; fi

# The web route, jobs, command and programs of the second system. Its stored data stays until you delete it.
close_old() {
  [ -x "$O/cn" ] || return 0
  "$O/schedule.sh" off || true
  if [[ "$("$O/caddy-route.sh" show)" == *BEGIN* ]]; then "$O/caddy-route.sh" remove | tail -1; fi
  "$O/cn" down </dev/null
  sudo rm -f "/usr/local/bin/$(basename "$OLD")"
  mv "$OLD" "$KEEP"
}

if cn_live; then
  if [ -d "$OLD" ]; then say "This system is ready; closing the second one"; close_old; fi
  echo "There is one system: $CORE_VIJAYA_PUBLIC_BASE_URL/staff/"; exit 0
fi
[ ! -e "$KEEP" ] || { echo "$KEEP exists already; rename it first" >&2; exit 1; }

echo "From two systems to one:"
echo "  stays      $CORE_VIJAYA_PUBLIC_BASE_URL   (command: $CN_INSTANCE)"
if [ "$take" = 1 ]; then
  echo "  moves in   the organisation, logins and patients of $(basename "$OLD") (same login ids, passwords and phone codes)"
  echo "  closes     $(sed -n 's/^CORE_VIJAYA_PUBLIC_BASE_URL=//p' "$OLD/config/core-vijaya.env")   (command: $(basename "$OLD"))"
else echo "  new        an empty organisation with first logins for the owner, a second approver and the developer"; fi
echo "  goes away  all sample people, patients and logins of the test system"
echo "Both are backed up first. About 10 minutes without service."
if [ -z "${CORE_VIJAYA_DEFAULTS:-}" ]; then printf 'Type ONE SYSTEM to continue: '; read -r a; [ "$a" = "ONE SYSTEM" ] || { echo "Nothing changed."; exit 1; }; fi
if [ "$take" = 0 ]; then say "Questions"; "$CN_REPO/ops/first-people.sh"; fi
sudo -n true 2>/dev/null || sudo -v

say "1/5 Backup"
mkdir -p "$CN_STATE"; touch "$CN_STATE/maintenance"
mine="" theirs="" finished=0 old_logins="$CN_ROOT/old-sample-logins"
back() {
  [ "$finished" = 0 ] || return 0
  trap - EXIT; set +e
  echo "This step did not work; putting everything back" >&2
  cn_set "$CN_ENV" CORE_VIJAYA_ENVIRONMENT demo; cn_load_env
  [ -z "$mine" ] || printf 'RESTORE\n' | CORE_VIJAYA_SKIP_SAFETY_BACKUP=1 "$CN_REPO/ops/restore.sh" "$mine"
  "$cn" up -d --wait --wait-timeout 420 </dev/null
  [ "$take" = 0 ] || "$O/cn" up -d --wait --wait-timeout 420 </dev/null
  find "$old_logins" -name '*.txt' -exec mv -t "$CN_SECRETS/onboarding" {} + 2>/dev/null
  rm -f "$CN_STATE/maintenance" "$OLD/state/maintenance"; echo "NOT CHANGED. Both systems are as before; the message above says what went wrong." >&2; exit 1
}
trap back EXIT
"$cn" stop gateway </dev/null; "$cn" up -d --wait postgres </dev/null
CORE_VIJAYA_LOCAL_ONLY=1 "$CN_REPO/ops/backup.sh" | tail -1; mine="$(cn_latest_backup)"
if [ "$take" = 1 ]; then
  mkdir -p "$OLD/state"; touch "$OLD/state/maintenance"
  "$O/cn" stop gateway backend </dev/null; "$O/cn" up -d --wait postgres </dev/null
  CORE_VIJAYA_LOCAL_ONLY=1 "$O/backup.sh" | tail -1
  theirs="$CN_BACKUPS/$(basename "$(find "$OLD/backups" -mindepth 1 -maxdepth 1 -type d -name '20*Z' | sort | tail -1)")"
  [ "$theirs" != "$mine" ]; cp -a "$OLD/backups/$(basename "$theirs")" "$theirs"
  "$O/cn" stop </dev/null   # frees the memory; starts again if something fails
fi

say "2/5 Organisation"
cn_set "$CN_ENV" CORE_VIJAYA_ENVIRONMENT production; cn_load_env
if [ "$take" = 1 ]; then
  printf 'RESTORE\n' | CORE_VIJAYA_SKIP_SAFETY_BACKUP=1 "$CN_REPO/ops/restore.sh" "$theirs" | grep -E '^Restored' ; touch "$CN_STATE/maintenance"
  cp "$OLD/config/organisation.env" "$CN_CONFIG_DIR/organisation.env"
else
  "$cn" stop gateway backend keycloak </dev/null
  cn_empty_databases
  "$cn" up -d --wait --wait-timeout 420 </dev/null
fi
mkdir -p "$old_logins" "$CN_SECRETS/onboarding"
find "$CN_SECRETS/onboarding" -name '*.txt' -exec mv -t "$old_logins" {} +
"$CN_REPO/ops/vijaya-setup.sh"

say "3/5 Settings"
if [ "$take" = 1 ]; then
  find "$OLD/secrets/onboarding" -name '*.txt' -exec cp -p -t "$CN_SECRETS/onboarding" {} + 2>/dev/null || true
  # The place for encrypted copies and the alerts, if they were set up only for the live system.
  if [ ! -f "$CN_SECRETS/offsite.env" ]; then for f in "$OLD"/secrets/offsite*; do [ ! -f "$f" ] || cp -p "$f" "$CN_SECRETS/"; done; fi
  if [ ! -f "$CN_SECRETS/alerts.env" ] && [ -f "$OLD/secrets/alerts.env" ]; then cp -p "$OLD/secrets/alerts.env" "$CN_SECRETS/"; fi
fi
"$CN_REPO/ops/schedule.sh" on

say "4/5 Check"
report="$("$CN_REPO/ops/status.sh")"
if grep FAIL <<<"$report"; then false; fi
if [ "$(cn_sql core_vijaya 'select count(*) from org.tenant where is_demo')" != 0 ]; then echo "sample data is still there" >&2; false; fi
echo "  all checks ok"
finished=1

say "5/5 Close the second system"
close_old
rm -f "$CN_STATE/maintenance"
CORE_VIJAYA_LOCAL_ONLY=1 "$CN_REPO/ops/backup.sh" | tail -1
cat <<TXT

ONE SYSTEM READY: $CORE_VIJAYA_PUBLIC_BASE_URL/staff/
  $CN_INSTANCE logins      first logins that were not used yet
  $CN_INSTANCE test-data   test logins and test patients for practice
  $CN_INSTANCE help        everything else
TXT
if [ "$take" = 1 ]; then echo "The closed system is kept in $KEEP. It uses no memory."; fi
