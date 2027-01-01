#!/usr/bin/env bash
# Encrypted copies of the backups outside this server (restic). Everything is encrypted here, before it leaves;
# the other side cannot read it. Without the recovery key nobody can, so keep the key somewhere else too.
#   offsite          set it up (or change it)
#   offsite run      copy the newest backup now (the nightly backup does this by itself)
#   offsite list     what is stored outside
#   offsite fetch    bring the newest copy back to this server
#   offsite key      show the recovery key
#   offsite file     one encrypted file to download to your own computer (works without any of the above)
#   offsite off      stop copying (stored copies stay)
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
umask 077
CONF="$CN_SECRETS/offsite.env"; KEY="$CN_SECRETS/offsite_recovery_key"; SSHKEY="$CN_SECRETS/offsite_ssh_key"
ensure_key() { [ -s "$KEY" ] || python3 -c 'import secrets; print("-".join(secrets.token_hex(3) for _ in range(8)))' > "$KEY"; }
load() { [ -f "$CONF" ] || { echo "not set up yet: $CN_INSTANCE offsite" >&2; exit 1; }; set -a; . "$CONF"; set +a; export RESTIC_PASSWORD_FILE="$KEY"; }
rs() {
  if [ "${OFFSITE_KIND:-}" = ssh ]; then
    restic -o "sftp.command=ssh -i $SSHKEY -p ${OFFSITE_SSH_PORT:-22} -o IdentitiesOnly=yes -o BatchMode=yes -o StrictHostKeyChecking=accept-new $OFFSITE_SSH_TARGET -s sftp" "$@"
  else restic "$@"; fi
}
need_restic() {
  command -v restic >/dev/null && return
  echo "Installing restic, the encryption and copy program (sudo)"; sudo apt-get update -qq; sudo apt-get install -y -qq restic >/dev/null
}
put() { printf '%s=%q\n' "$1" "$2" >> "$CONF.new"; }

setup() {
  need_restic; ensure_key; : > "$CONF.new"
  echo "Where should the encrypted copies go?"
  echo "  1  another server of yours (by SSH)"
  echo "  2  cloud storage (S3: AWS Mumbai, E2E Networks, Backblaze, Wasabi, ...)"
  echo "  3  a folder on this server (only useful if it is another disk)"
  echo "  4  not now"
  read -r -p "Number [4]: " n
  case "${n:-4}" in
    1) read -r -p "  User and address, for example backup@203.0.113.5: " target; read -r -p "  Port [22]: " port; read -r -p "  Folder there [core-vijaya-backup/$CN_INSTANCE]: " folder
       [ -s "$SSHKEY" ] || ssh-keygen -q -t ed25519 -N '' -C "$CN_INSTANCE backup" -f "$SSHKEY"
       echo; echo "  Add this line to ~/.ssh/authorized_keys on that server:"; echo; cat "$SSHKEY.pub"; echo
       read -r -p "  Press Enter when it is added "
       put OFFSITE_KIND ssh; put OFFSITE_SSH_TARGET "$target"; put OFFSITE_SSH_PORT "${port:-22}"
       put RESTIC_REPOSITORY "sftp:$target:${folder:-core-vijaya-backup/$CN_INSTANCE}" ;;
    2) read -r -p "  Endpoint [s3.ap-south-1.amazonaws.com]: " ep; read -r -p "  Bucket: " bucket; read -r -p "  Access key id: " id; read -r -s -p "  Secret key (not shown): " sk; echo
       put OFFSITE_KIND s3; put RESTIC_REPOSITORY "s3:https://${ep:-s3.ap-south-1.amazonaws.com}/$bucket/$CN_INSTANCE"; put AWS_ACCESS_KEY_ID "$id"; put AWS_SECRET_ACCESS_KEY "$sk" ;;
    3) read -r -p "  Folder: " folder; [[ "$folder" = /* ]] || { rm -f "$CONF.new"; echo "write the full path, starting with /" >&2; exit 1; }
       put OFFSITE_KIND folder; put RESTIC_REPOSITORY "$folder" ;;
    *) rm -f "$CONF.new"; echo "Nothing changed. You can also take a file home: $CN_INSTANCE offsite file"; return ;;
  esac
  old=""; [ ! -f "$CONF" ] || { old="$CONF.before"; cp "$CONF" "$old"; }
  mv "$CONF.new" "$CONF"; load
  if ! { rs cat config >/dev/null 2>&1 || rs init; } || ! run; then
    if [ -n "$old" ]; then mv "$old" "$CONF"; echo "It did not work; the earlier setting is back." >&2; else rm -f "$CONF"; echo "It did not work (message above). Nothing was saved; try again." >&2; fi
    exit 1
  fi
  rm -f "$CONF.before"
  echo; echo "Ready. The nightly backup now also goes there."
  echo "IMPORTANT: write the recovery key on paper, or into a password manager, NOT only on this server:  $CN_INSTANCE offsite key"
}

run() {
  load; local dir; dir="$(cn_latest_backup)"; [ -n "$dir" ] || { "$CN_REPO/ops/backup.sh"; return; }
  # Config and keys are needed to start the same system on a new server. One-time logins are not.
  rs backup --quiet --host "$CN_INSTANCE" --tag nightly --exclude "$CN_SECRETS/onboarding" "$dir" "$CN_CONFIG_DIR" "$CN_SECRETS"
  rs forget --quiet --host "$CN_INSTANCE" --group-by host --keep-daily 14 --keep-weekly 8 --keep-monthly 12 --prune
  # A part of the stored data is read back every time.
  rs check --quiet --read-data-subset=5%
  cn_mark offsite-ok; cn_log "encrypted copy stored outside"
}

fetch() {
  local to; load; to="$CN_ROOT/fetched-$(date +%Y%m%d-%H%M%S)"
  rs restore latest --host "$CN_INSTANCE" --target "$to" >/dev/null
  echo "Brought back. Backup folder:"; find "$to" -type d -name '20*Z' | sed 's/^/  /'
  echo "Put it into the system with: $CN_INSTANCE restore <that folder>"
}

file() {
  ensure_key; local dir out; dir="$(cn_latest_backup)"; [ -n "$dir" ] || { echo "no backup yet: $CN_INSTANCE backup" >&2; exit 1; }
  mkdir -p "$CN_ROOT/download"; out="$CN_ROOT/download/$CN_INSTANCE-$(basename "$dir").tar.gpg"
  tar -C "$CN_ROOT" --exclude=secrets/onboarding -cf - "backups/$(basename "$dir")" config secrets \
    | gpg --batch --yes --quiet --pinentry-mode loopback --symmetric --cipher-algo AES256 --passphrase-file "$KEY" -o "$out"
  find "$CN_ROOT/download" -name '*.tar.gpg' -mtime +2 -delete
  cn_mark offsite-file
  echo "Run this in PowerShell on your own computer:"; echo "  scp $(id -un)@$(cn_public_host):$out ."
  echo "It opens only with the recovery key:  $CN_INSTANCE offsite key"
}

case "${1:-setup}" in
  setup) setup ;; run) run ;; fetch) fetch ;; file) file ;;
  list) load; rs snapshots --host "$CN_INSTANCE" --compact ;;
  key) ensure_key; echo "Recovery key of $CN_INSTANCE. Write it on paper. Do not send it by chat or email:"; cat "$KEY" ;;
  off) rm -f "$CONF"; echo "No more copies outside. Stored copies and the recovery key stay." ;;
  *) sed -n '4,11p' "$0" | sed 's/^# \{0,1\}//'; exit 2 ;;
esac
