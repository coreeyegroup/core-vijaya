#!/usr/bin/env bash
# Security check of the server and this installation. Changes nothing.
#   security         show what is good and what is open
#   security fix     go through the open points of the server one by one; each asks first
set -uo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
open=0
good() { printf '  ok    %s\n' "$1"; }
todo() { printf '  OPEN  %s\n        -> %s\n' "$1" "$2"; open=$((open + 1)); }
note() { printf '  note  %s\n' "$1"; }
sshd_says() { sudo sshd -T 2>/dev/null | awk -v k="$1" '$1==k{print $2; exit}'; }
yes() { local a; read -r -p "$1 [y/N] " a; [[ "$a" =~ ^[Yy]$ ]]; }

if [ "${1:-}" = fix ]; then
  sudo -v || exit 1
  if ! dpkg -s unattended-upgrades >/dev/null 2>&1 || ! systemctl is-enabled -q unattended-upgrades 2>/dev/null; then
    yes "Install Ubuntu security updates automatically?" && { sudo apt-get install -y -qq unattended-upgrades >/dev/null; printf 'APT::Periodic::Update-Package-Lists "1";\nAPT::Periodic::Unattended-Upgrade "1";\n' | sudo tee /etc/apt/apt.conf.d/20auto-upgrades >/dev/null; sudo systemctl enable -q --now unattended-upgrades; echo "  done"; }
  fi
  if ! systemctl is-active -q fail2ban 2>/dev/null; then
    yes "Block addresses that try many wrong server passwords (fail2ban)?" && { sudo apt-get install -y -qq fail2ban >/dev/null; printf '[sshd]\nenabled = true\nbackend = systemd\nmaxretry = 6\nbantime = 15m\n' | sudo tee /etc/fail2ban/jail.d/core-vijaya.local >/dev/null; sudo systemctl enable -q fail2ban; sudo systemctl restart fail2ban; echo "  done"; }
  fi
  if [ "$(sshd_says passwordauthentication)" = yes ] || [ "$(sshd_says permitrootlogin)" = yes ]; then
    if [ -s "$HOME/.ssh/authorized_keys" ]; then
      echo "Server login only with your SSH key, not with a password, and never as root."
      echo "  Say yes only if you log in WITHOUT typing the server password. Keep this window open afterwards."
      if yes "Switch off password login and root login?"; then
        f=/etc/ssh/sshd_config.d/01-core-vijaya.conf
        printf 'PasswordAuthentication no\nKbdInteractiveAuthentication no\nPermitRootLogin no\n' | sudo tee "$f" >/dev/null
        if sudo sshd -t && [ "$(sshd_says passwordauthentication)" = no ]; then
          sudo systemctl reload ssh 2>/dev/null || sudo systemctl reload sshd
          echo "  done. NOW open a second window and log in. If that fails, undo it here:"; echo "  sudo rm $f && sudo systemctl reload ssh"
        else sudo rm -f "$f"; echo "  not changed: the server did not accept the setting"; fi
      fi
    else echo "Password login stays on: there is no SSH key for $(id -un) yet."; fi
  fi
  echo; set --
fi

echo "== This server"
if sudo -n true 2>/dev/null || sudo -v; then
  if [[ "$(sudo ufw status 2>/dev/null)" == *"Status: active"* ]]; then good "firewall is on"; else todo "the firewall is off" "sudo ufw allow OpenSSH && sudo ufw allow 80 && sudo ufw allow 443 && sudo ufw enable"; fi
  if [ "$(sshd_says passwordauthentication)" = no ]; then good "server login only with SSH key"; else todo "server login with a password is possible" "$CN_INSTANCE security fix"; fi
  if [ "$(sshd_says permitrootlogin)" = no ]; then good "no direct root login"; else todo "root can log in" "$CN_INSTANCE security fix"; fi
else note "server checks skipped (no sudo)"; fi
if systemctl is-enabled -q unattended-upgrades 2>/dev/null; then good "Ubuntu security updates are automatic"; else todo "Ubuntu security updates are not automatic" "$CN_INSTANCE security fix"; fi
if systemctl is-active -q fail2ban 2>/dev/null; then good "password guessing on the server is blocked"; else todo "password guessing on the server is not blocked" "$CN_INSTANCE security fix"; fi
[ ! -f /var/run/reboot-required ] || todo "Ubuntu wants a restart" "sudo reboot   (outside clinic hours; the systems start again by themselves)"

echo "== The system ($CORE_VIJAYA_PUBLIC_BASE_URL)"
if cn_is_ipv4 "$(cn_public_host)"; then note "the address is an IP number. It works and is encrypted; a domain is easier to trust: $CN_INSTANCE address https://your-domain/name"; else good "own domain"; fi
if cn_live; then
  n="$(cn_sql core_vijaya 'select count(*) from org.tenant where is_demo')"; if [ "$n" = 0 ]; then good "no sample organisation"; else todo "there is a sample organisation beside the real one" "ask the developer"; fi
fi
n="$(cn_sql core_vijaya "select count(*) from iam.user_account where status = 'ACTIVE' and not mfa_required")"
if [ "$n" = 0 ]; then good "every login needs the phone code"; else todo "$n login(s) work without the phone code" "in the system: More set-up screens -> Users and access -> the person -> one-time code"; fi
f="$(find "$CN_SECRETS/onboarding" -name '*.txt' -mtime +7 2>/dev/null | wc -l)"
if [ "$f" = 0 ]; then good "no old password files"; else todo "$f file(s) with first passwords are older than 7 days" "delete them when everybody has signed in: rm $CN_SECRETS/onboarding/*.txt"; fi
bad_mode="$(find "$CN_SECRETS" "$CN_CONFIG_DIR" -type f -perm /077 2>/dev/null | wc -l)"
if [ "$bad_mode" = 0 ]; then good "keys and settings are readable only by you"; else todo "$bad_mode key or settings file(s) can be read by others" "chmod -R go= $CN_SECRETS $CN_CONFIG_DIR"; fi
echo "== Backup and alerts"
age="$(cn_age_hours backup-ok)"; if [ -n "$age" ] && [ "$age" -lt 30 ]; then good "last backup $age hours ago"; else todo "no fresh backup" "$CN_INSTANCE backup"; fi
age="$(cn_age_hours restore-ok)"; if [ -n "$age" ] && [ "$age" -lt 200 ]; then good "last restore test $((age / 24)) days ago"; else todo "the newest backup was not test-restored" "$CN_INSTANCE restore-test"; fi
if [ -f "$CN_SECRETS/offsite.env" ]; then good "encrypted copies outside this server"; else todo "all backups are only on this server" "$CN_INSTANCE offsite"; fi
if [ -f "$CN_SECRETS/alerts.env" ]; then good "alerts to your phone"; else todo "nobody is told when something fails" "$CN_INSTANCE alerts"; fi
if [[ "$(crontab -l 2>/dev/null)" == *"# core-vijaya:$CN_INSTANCE"* ]]; then good "automatic jobs are on"; else todo "automatic jobs are off" "$CN_INSTANCE schedule on"; fi
repo="$(git -C "$CN_REPO" remote get-url origin | sed -E 's#^(https://|git@)github.com[:/]##; s#\.git$##')"
if [ "$(curl -s -o /dev/null -w '%{http_code}' --max-time 10 "https://api.github.com/repos/$repo")" = 200 ]; then note "the program code on GitHub is public (no patient data or keys are in it)"; fi
echo; if [ "$open" = 0 ]; then echo "Nothing open."; else echo "$open point(s) open. They do not stop the system."; fi
