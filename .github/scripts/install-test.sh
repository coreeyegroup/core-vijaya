#!/usr/bin/env bash
# Installs the system on this (throwaway) machine exactly as docs/operations/OPERATIONS.md says, and checks what
# no other test can: test and live side by side, real sign-in with the authenticator, backup, copy outside,
# restore, address change, update, login reset, health check with alerts.
# Runs as a user with uid 1000 and sudo. Argument: the folder with the checked-out code.
set -euo pipefail
src="$1"; here="$src/.github/scripts"; state="$HOME/state.json"
step() { printf '\n######## %s (%ss)\n' "$*" "$SECONDS"; }
fail() { echo "INSTALLATION TEST FAILED: $*" >&2; exit 1; }
has() { [[ "$1" == *"$2"* ]] || fail "expected '$2' in: $1"; }
trap 'rc=$?; if [ $rc -ne 0 ]; then for i in core-vijaya core-vijaya-live; do [ -x ~/$i/repo/ops/cn ] || continue; echo "==== $i"; ~/$i/repo/ops/cn ps -a; for s in backend keycloak gateway postgres; do ~/$i/repo/ops/cn logs --no-color --tail 8 $s 2>&1 | cut -c1-600; done; done; sudo journalctl -u caddy --no-pager | tail -15 | cut -c1-300; fi' EXIT
staff() { python3 "$here/staff.py" "$state" "$@"; }
# login id and one-time password from a login file: line that contains a text
first() { awk -v t="$2" 'index($0, t) {print $1, $2; exit}' "$1"; }

step "Prepare the machine"
ip="$(hostname -I | awk '{print $1}')"
echo "$ip clinic.local newclinic.local" | sudo tee -a /etc/hosts >/dev/null
sudo apt-get update -qq; sudo apt-get install -y -qq caddy restic cron >/dev/null; sudo systemctl start cron caddy
git clone -q --bare "$src" /tmp/origin.git; git -C /tmp/origin.git update-ref refs/heads/main "$(git -C "$src" rev-parse HEAD)"; git -C /tmp/origin.git symbolic-ref HEAD refs/heads/main
mkdir -p ~/core-vijaya; git clone -q /tmp/origin.git ~/core-vijaya/repo
T=~/core-vijaya/repo/ops; L=~/core-vijaya-live/repo/ops

step "Test system"
"$T/init-config.sh" https://clinic.local/core-vijaya; "$T/gen-secrets.sh" >/dev/null; "$T/preflight.sh"
"$T/cn" build --quiet; "$T/cn" up -d --wait --wait-timeout 420
# .local names get a certificate from Caddy's own authority; this machine has to trust it first.
"$T/caddy-init.sh" & w=$!
ca=/var/lib/caddy/.local/share/caddy/pki/authorities/local/root.crt
for _ in $(seq 30); do sudo test -s $ca && break; sleep 1; done
sudo cp $ca /usr/local/share/ca-certificates/caddy-test.crt; sudo update-ca-certificates >/dev/null; wait $w
"$T/caddy-route.sh" add | tail -3; "$T/vijaya-setup.sh"; "$T/schedule.sh" on; "$T/vijaya-day.sh"
git -C ~/core-vijaya/repo rev-parse HEAD > ~/core-vijaya/config/installed-version

step "Live system beside it"
CORE_VIJAYA_DEFAULTS=1 CORE_VIJAYA_LIVE_COMPANY="Vijaya Eye Clinic" "$T/live-install.sh"
CORE_VIJAYA_DEFAULTS=1 "$T/live-install.sh" > /tmp/again.txt || { cat /tmp/again.txt; fail "a second run must be harmless"; }
[ "$(ls ~/core-vijaya-live/secrets/onboarding | wc -l)" = 1 ] || fail "the second run created logins again"
status="$("$L/status.sh")"; ! grep FAIL <<<"$status" || fail "live status"
status="$("$T/status.sh")"; ! grep FAIL <<<"$status" || fail "test status after the live installation"
has "$(curl -fsS https://clinic.local/vijaya/)" Vijaya

step "Real sign-in with new password and authenticator, both systems"
live=https://clinic.local/vijaya
logins=(~/core-vijaya-live/secrets/onboarding/vijaya-logins-*.txt)
read -r dev pw < <(first "${logins[0]}" "Developer: full access"); read -r owner opw < <(first "${logins[0]}" "Owner")
has "$(staff $live "$dev" --first "$pw" me)" "demo=false centres=2"
has "$(staff $live "$owner" --first "$opw" me)" "demo=false centres=2"
samples=(~/core-vijaya/secrets/onboarding/vijaya-logins-*.txt)
read -r tdev tpw < <(first "${samples[0]}" "Developer: full access")
python3 "$here/staff.py" "$HOME/state-test.json" https://clinic.local/core-vijaya "$tdev" --first "$tpw" me | tee /tmp/t; has "$(cat /tmp/t)" "demo=true centres=2"
staff $live "$dev" patient Before

step "Backup, encrypted copy, restore test, download file"
printf '3\n/tmp/outside\n' | "$L/offsite.sh"
has "$("$L/offsite.sh" list)" core-vijaya-live
if grep -rqa "PGDMP\|core_vijaya" /tmp/outside; then fail "the copy outside is not encrypted"; fi
"$L/backup.sh"; "$L/restore-test.sh"
"$L/offsite.sh" file | tail -4; f=(~/core-vijaya-live/download/*.tar.gpg)
gpg --batch --quiet --pinentry-mode loopback --passphrase-file ~/core-vijaya-live/secrets/offsite_recovery_key -d "${f[0]}" | tar -t > /tmp/files.txt
has "$(cat /tmp/files.txt)" core_vijaya.dump; has "$(cat /tmp/files.txt)" secrets/pg_superuser_password
"$L/offsite.sh" fetch > /tmp/fetched.txt; cat /tmp/fetched.txt

step "Restore: what came after the backup is gone, logins still work"
staff $live "$dev" patient After
"$T/backup.sh" | tail -1; other=(~/core-vijaya/backups/20*Z)
if printf 'RESTORE\n' | "$L/restore.sh" "${other[0]}" > /tmp/mix.txt 2>&1; then fail "test data must not go into the live system"; fi
has "$(cat /tmp/mix.txt)" "never mixed"
printf 'RESTORE\n' | "$L/restore.sh" "$(sed -n 's/^  \(.*20.*Z\)$/\1/p' /tmp/fetched.txt | head -1)" | tee /tmp/restore.txt
has "$(cat /tmp/restore.txt)" "Restored: 1 patients"
has "$(staff $live "$dev" me)" "demo=false"

step "Move to another address"
CORE_VIJAYA_DEFAULTS=1 "$L/change-address.sh" https://newclinic.local/eye
live=https://newclinic.local/eye
has "$(staff $live "$dev" me)" "demo=false centres=2"
status="$("$L/status.sh")"; ! grep FAIL <<<"$status" || fail "status after the move"
[ "$(curl -s -o /dev/null -w '%{http_code}' https://clinic.local/core-vijaya/staff/)" = 200 ] || fail "the test system must not move"
if CORE_VIJAYA_DEFAULTS=1 "$L/change-address.sh" https://nowhere.invalid/eye; then fail "a name without DNS must be refused"; fi

step "Login reset with the real identity server"
cp "$state" /tmp/state-wrong.json; sed -i "s/Changed-/Wrong-/g" /tmp/state-wrong.json
for _ in 1 2 3 4 5 6; do python3 "$here/staff.py" /tmp/state-wrong.json $live "$owner" me >/dev/null 2>&1 && fail "a wrong password was accepted"; done
if staff $live "$owner" me >/dev/null 2>&1; then fail "no lock after many wrong passwords"; fi
"$L/reset-login.sh" "$owner"; r=(~/core-vijaya-live/secrets/onboarding/login-reset-*.txt)
if staff $live "$owner" me; then fail "the old password still works"; fi
read -r _ opw < <(first "${r[0]}" "reset from the server console")
has "$(staff $live "$owner" --first "$opw" me)" "demo=false"

step "Update"
git clone -q /tmp/origin.git /tmp/new; git -C /tmp/new -c user.name=t -c user.email=t@t.invalid commit -q --allow-empty -m "Next version"; git -C /tmp/new push -q origin main
git -C ~/core-vijaya-live/repo remote set-url origin /tmp/origin.git
core-vijaya-live update -y | tee /tmp/update.txt
has "$(cat /tmp/update.txt)" "ADVICE: the test system does not have this version yet"; has "$(cat /tmp/update.txt)" "Update complete"
has "$(staff $live "$dev" me)" "demo=false centres=2"

step "Health check and alerts"
export CORE_VIJAYA_SKIP_CERT_AGE=1
"$L/watch.sh" || fail "everything is fine, but the health check found a problem"
python3 - > /dev/null 2>&1 <<'PY' &
import http.server
class H(http.server.BaseHTTPRequestHandler):
    def do_POST(self):
        open('/tmp/alerts.txt','ab').write(self.rfile.read(int(self.headers['Content-Length']))+b'\n'); self.send_response(200); self.end_headers()
    def log_message(self,*a): pass
http.server.HTTPServer(('127.0.0.1',9911),H).serve_forever()
PY
receiver=$!; sleep 1; printf '3\nhttp://127.0.0.1:9911/hook\n\n' | "$L/alerts.sh"
"$L/cn" stop backend >/dev/null 2>&1
"$L/watch.sh" || true; [ "$(wc -l < /tmp/alerts.txt)" = 1 ] || fail "an alert after only one failed check"
"$L/watch.sh" || true; grep -q "service backend" /tmp/alerts.txt || fail "no alert"
n="$(wc -l < /tmp/alerts.txt)"; "$L/watch.sh" || true; [ "$(wc -l < /tmp/alerts.txt)" = "$n" ] || fail "the same alert was sent again"
"$L/cn" start backend >/dev/null 2>&1; "$L/cn" up -d --wait --wait-timeout 300 >/dev/null 2>&1; "$L/watch.sh"; grep -q "Solved: service-backend" /tmp/alerts.txt || fail "no all-clear"
cat /tmp/alerts.txt; kill $receiver

step "Schedule and security check"
echo '5 5 * * * /home/other/job.sh' > /tmp/c; crontab -l >> /tmp/c; echo '15 21 * * * $HOME/core-vijaya-live/repo/ops/backup.sh >> x 2>&1' >> /tmp/c; crontab /tmp/c
"$L/schedule.sh" on; crontab -l
[ "$(crontab -l | grep -c 'core-vijaya-live/repo/ops/backup.sh')" = 1 ] || fail "double backup job"
has "$(crontab -l)" /home/other/job.sh
[ "$(crontab -l | grep -c '# core-vijaya:core-vijaya$')" = 3 ] || fail "jobs of the test system"
"$L/security.sh" | tee /tmp/sec.txt; grep -q "ok    no sample data" /tmp/sec.txt && grep -q "ok    every login needs the phone code" /tmp/sec.txt || fail "security check"
step "INSTALLATION TEST PASSED"
