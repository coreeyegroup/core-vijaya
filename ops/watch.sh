#!/usr/bin/env bash
# Health check, every 5 minutes from cron. Sends an alert when something fails twice in a row, a reminder once a
# day while it lasts, and a message when it is fine again. Also used by "security". Read-only.
set -uo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
mkdir -p "$CN_STATE/problems"; chmod 700 "$CN_STATE"
exec 9> "$CN_STATE/watch.lock"; flock -n 9 || exit 0
# Quiet during an update or restore, but not for ever if one was interrupted.
if [ -n "$(find "$CN_STATE/maintenance" -mmin -60 2>/dev/null)" ]; then exit 0; fi
problems=()
bad() { problems+=("$1|$2"); }
url="$CORE_VIJAYA_PUBLIC_BASE_URL"; host="$(cn_public_host)"

for s in postgres keycloak backend orthanc gateway; do
  st="$("$CN_REPO/ops/cn" ps --format '{{.State}} {{.Health}}' "$s" 2>/dev/null)"
  case "$st" in "running healthy"|"running ") ;; *) bad "service-$s" "The service $s is not running well (${st:-stopped}).";; esac
done
c="$(curl -s -o /dev/null -w '%{http_code}' --max-time 15 "$url/api/v1/me")"
[ "$c" = 401 ] || bad web "The web address does not answer correctly (got $c)."
c="$(curl -s -o /dev/null -w '%{http_code}' --max-time 15 "$url/auth/realms/core-vijaya/.well-known/openid-configuration")"
[ "$c" = 200 ] || bad signin "Sign-in does not work (got $c)."
end="$(echo | timeout 15 openssl s_client -connect "$host:443" -servername "$host" 2>/dev/null | openssl x509 -noout -enddate 2>/dev/null | cut -d= -f2)"
if [ -n "$end" ]; then
  left=$(( ( $(date -d "$end" +%s) - $(date +%s) ) / 3600 )); limit=336; if cn_is_ipv4 "$host"; then limit=40; fi
  [ "$left" -ge "$limit" ] || [ -n "${CORE_VIJAYA_SKIP_CERT_AGE:-}" ] || bad certificate "The security certificate ends in $left hours and was not renewed."
fi
disk="$(df --output=pcent "$CN_ROOT" | tail -1 | tr -dc 0-9)"
[ "$disk" -lt 85 ] || bad disk "The disk is $disk% full."
mem="$(free -m | awk '/^Mem:/{print $7}')"
[ "$mem" -ge 400 ] || bad memory "Only $mem MB memory is free."
age="$(cn_age_hours backup-ok)"
if [ -z "$age" ]; then bad backup "There is no backup yet."; elif [ "$age" -ge 30 ]; then bad backup "The last good backup is $age hours old."; fi
if [ -f "$CN_SECRETS/offsite.env" ]; then age="$(cn_age_hours offsite-ok)"; [ -n "$age" ] && [ "$age" -lt 30 ] || bad offsite "The last copy outside the server is ${age:-?} hours old."; fi
age="$(cn_age_hours restore-ok)"; [ -z "$age" ] || [ "$age" -lt 200 ] || bad restore-test "The last successful restore test is $((age / 24)) days old."

now="$(date +%s)"; names=" "
for p in "${problems[@]}"; do
  n="${p%%|*}"; text="${p#*|}"; names="$names$n "; f="$CN_STATE/problems/$n"
  printf '%s  PROBLEM %s: %s\n' "$(date -u +%FT%TZ)" "$n" "$text"
  # File: first seen, last alert (0 = not told yet)
  if [ ! -f "$f" ]; then echo "$now 0" > "$f"; [ -n "${CORE_VIJAYA_ALERT_NOW:-}" ] || continue; fi
  read -r first told < "$f"
  if [ "$told" = 0 ] || [ $(( now - told )) -ge 86400 ]; then
    "$CN_REPO/ops/alerts.sh" send "problem" "$text
See: $CN_INSTANCE status" && echo "$first $now" > "$f"
  fi
done
for f in "$CN_STATE"/problems/*; do
  [ -f "$f" ] || continue; n="$(basename "$f")"
  case "$names" in *" $n "*) ;; *)
    read -r _ told < "$f"; printf '%s  fine again: %s\n' "$(date -u +%FT%TZ)" "$n"
    if [ "$told" = 0 ] || "$CN_REPO/ops/alerts.sh" send "fine again" "Solved: $n" default; then rm -f "$f"; fi ;;
  esac
done
date +%s > "$CN_STATE/watched"
tail -n 2000 "$CN_STATE/watch.log" > "$CN_STATE/.log" 2>/dev/null && cat "$CN_STATE/.log" > "$CN_STATE/watch.log"; rm -f "$CN_STATE/.log"
if [ -f "$CN_SECRETS/alerts.env" ]; then
  . "$CN_SECRETS/alerts.env"
  [ -z "${HEARTBEAT_URL:-}" ] || curl -fsS --max-time 15 -o /dev/null -K - <<<"url = \"$HEARTBEAT_URL\"" || true
fi
[ ${#problems[@]} -eq 0 ]
