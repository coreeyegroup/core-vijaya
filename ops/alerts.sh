#!/usr/bin/env bash
# Messages to your phone when something on the server fails. They never contain patient or staff data.
#   alerts          set up          alerts test   send a test message       alerts off   stop
#   alerts send "title" "text"      (used by the health check)
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
CONF="$CN_SECRETS/alerts.env"; umask 077
send() {
  [ -f "$CONF" ] || return 1
  set -a; . "$CONF"; set +a
  local title="$CN_INSTANCE: $1" ok=1
  # Keys go in through standard input, not the command line, where other users of the server could see them.
  if [ -n "${ALERT_NTFY_URL:-}" ]; then curl -fsS --max-time 15 -o /dev/null -H "Title: $title" -H "Priority: ${3:-high}" -d "$2" -K - <<<"url = \"$ALERT_NTFY_URL\"" || ok=0; fi
  if [ -n "${ALERT_TELEGRAM_TOKEN:-}" ]; then curl -fsS --max-time 15 -o /dev/null --data-urlencode "chat_id=$ALERT_TELEGRAM_CHAT" --data-urlencode "text=$title
$2" -K - <<<"url = \"https://api.telegram.org/bot$ALERT_TELEGRAM_TOKEN/sendMessage\"" || ok=0; fi
  if [ -n "${ALERT_WEBHOOK_URL:-}" ]; then
    python3 -c 'import json,sys; print(json.dumps({"title": sys.argv[1], "text": sys.argv[1] + "\n" + sys.argv[2]}))' "$title" "$2" > "$CN_STATE/.alert.json"
    curl -fsS --max-time 15 -o /dev/null -H 'Content-Type: application/json' -d "@$CN_STATE/.alert.json" -K - <<<"url = \"$ALERT_WEBHOOK_URL\"" || ok=0; fi
  [ "$ok" = 1 ]
}
setup() {
  echo "How do you want to be told?"
  echo "  1  ntfy: a free phone app, no account (easiest)"
  echo "  2  Telegram"
  echo "  3  another service by web address (webhook)"
  echo "  4  not now"
  read -r -p "Number [4]: " n; local new="$CONF.new"; : > "$new"
  case "${n:-4}" in
    1) t="$(python3 -c 'import secrets; print(secrets.token_hex(12))')"; printf 'ALERT_NTFY_URL=https://ntfy.sh/cv-%s\n' "$t" >> "$new"
       echo "  1. Install the app \"ntfy\" (Play Store or App Store)."; echo "  2. In the app choose + and enter this topic name:  cv-$t"; echo "     Keep the name private: whoever knows it can read the messages."
       read -r -p "  Press Enter when it is done " ;;
    2) echo "  In Telegram write to @BotFather, send /newbot, and copy the token. Then send any message to your new bot."
       read -r -s -p "  Bot token (not shown): " tok; echo; read -r -p "  Your chat id (write to @userinfobot to see it): " chat
       printf 'ALERT_TELEGRAM_TOKEN=%q\nALERT_TELEGRAM_CHAT=%q\n' "$tok" "$chat" >> "$new" ;;
    3) read -r -p "  Web address: " u; printf 'ALERT_WEBHOOK_URL=%q\n' "$u" >> "$new" ;;
    *) rm -f "$new"; echo "Nothing changed."; return ;;
  esac
  echo "If the whole server stops, it cannot send anything. A free outside watcher (for example healthchecks.io) can: create a check"
  echo "there with a period of 15 minutes and paste its address, or press Enter to skip."
  read -r -p "  Address: " hb; [ -z "$hb" ] || printf 'HEARTBEAT_URL=%q\n' "$hb" >> "$new"
  mv "$new" "$CONF"; mkdir -p "$CN_STATE"
  if send "test message" "Alerts of the $(cn_kind) work." default; then echo "Test message sent. If it did not arrive, run: $CN_INSTANCE alerts"; else echo "The test message could NOT be sent. Check what you entered and run it again: $CN_INSTANCE alerts" >&2; exit 1; fi
}
case "${1:-setup}" in
  setup) setup ;;
  test) send "test message" "Alerts of the $(cn_kind) work." default && echo "Sent." || { echo "Not sent. Set it up with: $CN_INSTANCE alerts" >&2; exit 1; } ;;
  send) mkdir -p "$CN_STATE"; send "$2" "$3" "${4:-high}" ;;
  off) rm -f "$CONF"; echo "No more messages." ;;
  *) sed -n '3,4p' "$0" | sed 's/^# //'; exit 2 ;;
esac
