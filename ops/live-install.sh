#!/usr/bin/env bash
# Installs the LIVE system beside the test system on the same server (ADR-0022): its own database,
# logins, address, backups and ~/core-vijaya-live folder. The test system keeps running and is not changed.
# No sample patients, staff or prices. Every answer has a default and can be changed later.
# Safe to run again: it continues where it stopped. CORE_VIJAYA_DEFAULTS=1 asks nothing.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
say() { printf '\n==> %s\n' "$*"; }
cn_live && { echo "this is the live system already" >&2; exit 1; }
LIVE="${CN_ROOT}-live"; LC="$LIVE/config/core-vijaya.env"; PEOPLE="$LIVE/config/organisation.env"
umask 077

ask() { # variable, question, default
  local cur answer=""; cur="$( [ -f "$PEOPLE" ] && sed -n "s/^$1=//p" "$PEOPLE" || true)"; cur="${cur:-${!1:-$3}}"
  [ -n "${CORE_VIJAYA_DEFAULTS:-}" ] || read -r -p "  $2 [$cur]: " answer
  cn_set "$PEOPLE" "$1" "${answer:-$cur}"
}

say "1/7 Questions (press Enter to accept the answer in brackets; everything can be changed later)"
mkdir -p "$LIVE/config"; chmod 700 "$LIVE" "$LIVE/config"
if [ ! -f "$LIVE/state/organisation-ready" ]; then
  ask CORE_VIJAYA_LIVE_COMPANY "Registered company name (printed on bills)" "Vijaya Eye Clinic"
  ask CORE_VIJAYA_LIVE_OWNER_GIVEN "Owner, first name" "Vijaya"
  ask CORE_VIJAYA_LIVE_OWNER_FAMILY "Owner, last name" "Owner"
  ask CORE_VIJAYA_LIVE_OWNER_EMAIL "Owner, email" "owner@vijaya.invalid"
  ask CORE_VIJAYA_LIVE_DEVELOPER_GIVEN "Developer, first name" "System"
  ask CORE_VIJAYA_LIVE_DEVELOPER_FAMILY "Developer, last name" "Developer"
  ask CORE_VIJAYA_LIVE_DEVELOPER_EMAIL "Developer, email" "developer@vijaya.invalid"
  ask CORE_VIJAYA_LIVE_STANDBY_GIVEN "Second approver (a trusted person), first name" "Second"
  ask CORE_VIJAYA_LIVE_STANDBY_FAMILY "Second approver, last name" "Approver"
  ask CORE_VIJAYA_LIVE_STANDBY_EMAIL "Second approver, email" "standby@vijaya.invalid"
  ask CORE_VIJAYA_LIVE_SAMPLE_PRICES "Start with the sample price list? yes or no" "no"
fi
address="$( [ -f "$LC" ] && sed -n 's/^CORE_VIJAYA_PUBLIC_BASE_URL=//p' "$LC" || true)"
if [ -z "$address" ]; then
  address="${CORE_VIJAYA_LIVE_ADDRESS:-https://$(cn_public_host)/vijaya}"
  if [ -z "${CORE_VIJAYA_DEFAULTS:-}" ]; then read -r -p "  Web address [$address]: " a; address="${a:-$address}"; fi
fi
address="${address%/}"
[[ "$address" =~ ^https://[A-Za-z0-9.-]+/[A-Za-z0-9._-]+$ ]] || { echo "the address must look like https://$(cn_public_host)/vijaya" >&2; exit 1; }
path="${address##*/}"
[ "$address" != "$CORE_VIJAYA_PUBLIC_BASE_URL" ] || { echo "the live system needs another address than the test system" >&2; exit 1; }

say "2/7 Program files"
if [ ! -d "$LIVE/repo/.git" ]; then
  (umask 022; git clone -q "$CN_REPO" "$LIVE/repo")
  git -C "$LIVE/repo" remote set-url origin "$(git -C "$CN_REPO" remote get-url origin)"
fi
L="$LIVE/repo/ops"
git -C "$LIVE/repo" log -1 --format='  version %h, %cs'

say "3/7 Settings and keys"
if [ ! -f "$LC" ]; then
  cn_set "$LC.new" CORE_VIJAYA_ENVIRONMENT production
  cn_set "$LC.new" CORE_VIJAYA_PUBLIC_BASE_URL "$address"
  cn_set "$LC.new" CORE_VIJAYA_BASE_PATH "/$path"
  cn_set "$LC.new" CORE_VIJAYA_HTTP_PORT 18500
  cn_set "$LC.new" CORE_VIJAYA_KC_ADMIN_PORT 18580
  cn_set "$LC.new" CORE_VIJAYA_DICOM_PORT 4243
  cn_set "$LC.new" CORE_VIJAYA_NET_INTERNAL 172.29.86
  cn_set "$LC.new" CORE_VIJAYA_NET_EDGE 172.29.87
  mv "$LC.new" "$LC"
fi
"$L/init-config.sh"; "$L/gen-secrets.sh" | tail -2
free_mb="$(free -m | awk '/^Mem:/{print $7}')"
[ "$free_mb" -ge 4000 ] || echo "  NOTE: only ${free_mb} MB memory is free. Two systems need about 4000 MB more; if it is slow, stop the test system: $CN_INSTANCE stop"

say "4/7 Build and start (10 to 20 minutes the first time)"
checks="$("$L/preflight.sh")" || { grep FAIL <<<"$checks"; exit 1; }
"$L/cn" build
"$L/cn" up -d --wait --wait-timeout 420

say "5/7 Organisation and first logins"
"$L/vijaya-setup.sh" | tail -3
mkdir -p "$LIVE/state"; date +%s > "$LIVE/state/organisation-ready"

say "6/7 Web address and command (sudo)"
if [[ "$("$L/caddy-route.sh" show)" != *BEGIN* ]]; then "$L/caddy-route.sh" add | tail -3; fi
sudo ln -sf "$L/core-vijaya" "/usr/local/bin/$(basename "$LIVE")"

say "7/7 Nightly backup, weekly restore test, monitoring"
"$L/schedule.sh" on
"$L/backup.sh" | tail -1
git -C "$LIVE/repo" rev-parse HEAD > "$LIVE/config/installed-version"
"$L/status.sh" | grep -E '^ +FAIL' && echo "a check failed, see above" || echo "  all checks ok"
cmd="$(basename "$LIVE")"
cat <<TXT

LIVE SYSTEM READY: $address/staff/
  $cmd logins        first logins (owner, second approver, developer)
  $cmd offsite       encrypted copies outside this server
  $cmd alerts        messages to your phone when something fails
  $cmd security      security check of this server
  $cmd help          everything else
TXT
