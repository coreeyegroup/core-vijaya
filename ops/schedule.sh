#!/usr/bin/env bash
# Automatic jobs of this installation in the user's crontab: on | off | show.
#   every night     backup (and the copy outside the server, if set up)
#   every Sunday    test restore of the newest backup
#   every 5 minutes health check with alerts
# Only lines of this installation are touched; other jobs on the server stay as they are.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
tag="# core-vijaya:$CN_INSTANCE"
# Times are Indian time; cron uses the server's time zone. Live and test never run together.
at() { date -d "TZ=\"Asia/Kolkata\" 2027-01-03 $1" '+%-M %-H'; }
weekday() { date -d "TZ=\"Asia/Kolkata\" 2027-01-03 $1" '+%w'; }
if cn_live; then night=02:15 sunday=04:00 every='*/5'; else night=03:15 sunday=05:00 every='2-59/5'; fi
current="$(crontab -l 2>/dev/null || true)"
# Earlier instructions had a line without the tag; it is replaced, or the backup would run twice.
others="$(grep -vF "$tag" <<<"$current" | grep -vE "(\\\$HOME|$HOME|~)/$CN_INSTANCE/repo/ops/backup.sh" || true)"
job() { printf '%s %q >> %q 2>&1 %s\n' "$1" "$2" "$3" "$tag"; }
case "${1:-show}" in
  on)
    mkdir -p "$CN_BACKUPS" "$CN_STATE"; chmod 700 "$CN_BACKUPS" "$CN_STATE"
    { [ -z "$others" ] || printf '%s\n' "$others"
      job "$(at $night) * * *" "$CN_REPO/ops/backup.sh" "$CN_BACKUPS/backup.log"
      job "$(at $sunday) * * $(weekday $sunday)" "$CN_REPO/ops/restore-test.sh" "$CN_BACKUPS/restore-test.log"
      job "$every * * * *" "$CN_REPO/ops/watch.sh" "$CN_STATE/watch.log"
    } | crontab -
    echo "  automatic: backup every night $night, restore test every Sunday $sunday (Indian time), health check every 5 minutes" ;;
  off) if [ -n "$others" ]; then printf '%s\n' "$others" | crontab -; else crontab -r 2>/dev/null || true; fi; echo "  automatic jobs of $CN_INSTANCE removed" ;;
  show) grep -F "$tag" <<<"$current" || echo "  no automatic jobs (switch on: $CN_INSTANCE schedule on)" ;;
  *) echo "usage: schedule on|off|show" >&2; exit 2 ;;
esac
