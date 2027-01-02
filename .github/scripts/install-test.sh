#!/usr/bin/env bash
# Installs the system on this (throwaway) machine exactly as docs/operations/OPERATIONS.md says, and checks what
# no other test can: the way from the earlier two systems (Phase 6) to one, real sign-in with the authenticator,
# test patients apart from real ones, backup, copy outside, restore, address change, an update that works and one
# that fails, login reset, health check with alerts.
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

PHASE6=c6d0899   # the last version with two systems

step "Prepare the machine"
ip="$(hostname -I | awk '{print $1}')"
echo "$ip clinic.local newclinic.local" | sudo tee -a /etc/hosts >/dev/null
sudo apt-get update -qq; sudo apt-get install -y -qq caddy restic cron >/dev/null; sudo systemctl start cron caddy
git clone -q --bare "$src" /tmp/origin.git; git -C /tmp/origin.git update-ref refs/heads/main "$PHASE6"; git -C /tmp/origin.git symbolic-ref HEAD refs/heads/main
mkdir -p ~/core-vijaya; git clone -q /tmp/origin.git ~/core-vijaya/repo
T=~/core-vijaya/repo/ops; L=~/core-vijaya/repo/ops

step "As on the server today: test system (Phase 6)"
"$T/init-config.sh" https://clinic.local/core-vijaya; "$T/gen-secrets.sh" >/dev/null; "$T/preflight.sh"
"$T/cn" build --quiet; "$T/cn" up -d --wait --wait-timeout 420
# .local names get a certificate from Caddy's own authority; this machine has to trust it first.
"$T/caddy-init.sh" & w=$!
ca=/var/lib/caddy/.local/share/caddy/pki/authorities/local/root.crt
for _ in $(seq 30); do sudo test -s $ca && break; sleep 1; done
sudo cp $ca /usr/local/share/ca-certificates/caddy-test.crt; sudo update-ca-certificates >/dev/null; wait $w
"$T/caddy-route.sh" add | tail -3; "$T/vijaya-setup.sh"; "$T/schedule.sh" on; "$T/vijaya-day.sh"
git -C ~/core-vijaya/repo rev-parse HEAD > ~/core-vijaya/config/installed-version

step "As on the server today: live system beside it (Phase 6), in use"
CORE_VIJAYA_DEFAULTS=1 CORE_VIJAYA_LIVE_COMPANY="Vijaya Eye Clinic" "$T/live-install.sh" | tail -12
logins=(~/core-vijaya-live/secrets/onboarding/vijaya-logins-*.txt)
read -r dev pw < <(first "${logins[0]}" "Developer: full access"); read -r owner opw < <(first "${logins[0]}" "Owner")
has "$(staff https://clinic.local/vijaya "$dev" --first "$pw" me)" "demo=false centres=2"
has "$(staff https://clinic.local/vijaya "$dev" patient Early)" "patient registered: NH00000001"

step "Update to this version, then one system"
git -C /tmp/origin.git fetch -q "$src" HEAD; git -C /tmp/origin.git update-ref refs/heads/main FETCH_HEAD
sudo ln -sf "$T/core-vijaya" /usr/local/bin/core-vijaya
core-vijaya update -y > /tmp/update.txt 2>&1 || { tail -40 /tmp/update.txt; fail "update from Phase 6"; }
has "$(cat /tmp/update.txt)" "core-vijaya one-system"
if printf 'no\n' | core-vijaya one-system >/dev/null; then fail "one-system must ask first"; fi
# A step that fails in the middle puts both systems back.
chmod -x "$T/vijaya-setup.sh"
if CORE_VIJAYA_DEFAULTS=1 core-vijaya one-system > /tmp/back.txt 2>&1; then fail "one-system did not notice the failure"; fi
chmod +x "$T/vijaya-setup.sh"; has "$(cat /tmp/back.txt)" "Both systems are as before"
has "$(staff https://clinic.local/vijaya "$dev" find Early)" "NH00000001"
status="$("$T/status.sh")"; ! grep FAIL <<<"$status" || fail "the first system after going back"
has "$("$T/cn" exec -T postgres psql -U postgres -d core_vijaya -Atc 'select count(*) from patient.patient' </dev/null)" 15
CORE_VIJAYA_DEFAULTS=1 core-vijaya one-system
live=https://clinic.local/core-vijaya
[ ! -e ~/core-vijaya-live ] && [ ! -e /usr/local/bin/core-vijaya-live ] || fail "the second system is still there"
[ -z "$(docker ps -aq --filter label=com.docker.compose.project=core-vijaya-live)" ] || fail "containers of the second system"
if grep -qi "core.vijaya.live" <(crontab -l; sudo cat /etc/caddy/Caddyfile); then fail "jobs or web route of the second system"; fi
has "$(CORE_VIJAYA_DEFAULTS=1 core-vijaya one-system)" "There is one system"
status="$("$L/status.sh")"; ! grep FAIL <<<"$status" || fail "status"
# The developer signs in with the password and phone code from before; the owner uses the one-time password that was never used.
has "$(staff $live "$dev" me)" "demo=false centres=2 test=false"
has "$(staff $live "$owner" --first "$opw" me)" "demo=false centres=2"
has "$(staff $live "$dev" find Early)" "NH00000001"
has "$(staff $live "$dev" patient Before)" "patient registered: VEC000002"

step "Test patients in the same system"
core-vijaya test-data | tee /tmp/td.txt; has "$(cat /tmp/td.txt)" "Test day ready: 15"
samples=(~/core-vijaya/secrets/onboarding/test-logins-*.txt)
read -r tdesk tpw < <(first "${samples[0]}" "Reception Vijayanagar"); [[ "$tdesk" == t1* ]] || fail "test login id is $tdesk"
has "$(staff $live "$tdesk" --first "$tpw" me)" "demo=false centres=1 test=true"
has "$(staff $live "$tdesk" find Early)" "found: nobody"
has "$(staff $live "$tdesk" find Savitha)" "TEST0000"
has "$(staff $live "$tdesk" patient Practice)" "patient registered: TEST0000"
has "$(staff $live "$dev" find Savitha)" "found: nobody"
has "$(staff $live "$dev" --test find Savitha)" "TEST0000"
has "$(staff $live "$dev" --test find Early)" "found: nobody"
core-vijaya test-data clear -y | tee /tmp/td.txt; has "$(cat /tmp/td.txt)" "Test patients deleted: 16"
has "$(staff $live "$dev" --test find Savitha)" "found: nobody"; has "$(staff $live "$dev" find Early)" "NH00000001"

step "Optional modules: all off, one on, off again"
if core-vijaya module | grep -q "  on "; then fail "an optional module is on by itself"; fi
core-vijaya module pharmacy on | tee /tmp/mod.txt; has "$(cat /tmp/mod.txt)" "Modules switched on: pharmacy"
has "$(core-vijaya module)" "on   pharmacy"
core-vijaya module messages on > /dev/null; has "$(core-vijaya module)" "on   messages"
core-vijaya module pharmacy off > /dev/null; has "$(core-vijaya module)" "off  pharmacy"
if core-vijaya module everything on > /dev/null 2>&1; then fail "an unknown module must be refused"; fi
has "$(staff $live "$dev" find Early)" "NH00000001"

step "Backup, encrypted copy, restore test, download file"
printf '3\n/tmp/outside\n' | "$L/offsite.sh"
has "$("$L/offsite.sh" list)" core-vijaya
if grep -rqa "PGDMP\|core_vijaya" /tmp/outside; then fail "the copy outside is not encrypted"; fi
"$L/backup.sh"; "$L/restore-test.sh"
"$L/offsite.sh" file | tail -4; f=(~/core-vijaya/download/*.tar.gpg)
gpg --batch --quiet --pinentry-mode loopback --passphrase-file ~/core-vijaya/secrets/offsite_recovery_key -d "${f[0]}" | tar -t > /tmp/files.txt
has "$(cat /tmp/files.txt)" core_vijaya.dump; has "$(cat /tmp/files.txt)" secrets/pg_superuser_password
"$L/offsite.sh" fetch > /tmp/fetched.txt; cat /tmp/fetched.txt

step "Restore: what came after the backup is gone, logins still work"
staff $live "$dev" patient After
for d in ~/core-vijaya/backups/20*Z; do if grep -q ENVIRONMENT=demo "$d/about.txt"; then other="$d"; fi; done
if printf 'RESTORE\n' | "$L/restore.sh" "$other" > /tmp/mix.txt 2>&1; then fail "sample data must not replace real data"; fi
has "$(cat /tmp/mix.txt)" "never mixed"
printf 'RESTORE\n' | "$L/restore.sh" "$(sed -n 's/^  \(.*20.*Z\)$/\1/p' /tmp/fetched.txt | head -1)" | tee /tmp/restore.txt
has "$(cat /tmp/restore.txt)" "Restored: 2 patients"
has "$(staff $live "$dev" me)" "demo=false"

step "Move to another address"
CORE_VIJAYA_DEFAULTS=1 "$L/change-address.sh" https://newclinic.local/eye
live=https://newclinic.local/eye
has "$(staff $live "$dev" me)" "demo=false centres=2"
status="$("$L/status.sh")"; ! grep FAIL <<<"$status" || fail "status after the move"
if CORE_VIJAYA_DEFAULTS=1 "$L/change-address.sh" https://nowhere.invalid/eye; then fail "a name without DNS must be refused"; fi

step "Login reset with the real identity server"
cp "$state" /tmp/state-wrong.json; sed -i "s/Changed-/Wrong-/g" /tmp/state-wrong.json
for _ in 1 2 3 4 5 6; do python3 "$here/staff.py" /tmp/state-wrong.json $live "$owner" me >/dev/null 2>&1 && fail "a wrong password was accepted"; done
if staff $live "$owner" me >/dev/null 2>&1; then fail "no lock after many wrong passwords"; fi
"$L/reset-login.sh" "$owner"; r=(~/core-vijaya/secrets/onboarding/login-reset-*.txt)
if staff $live "$owner" me; then fail "the old password still works"; fi
read -r _ opw < <(first "${r[0]}" "reset from the server console")
has "$(staff $live "$owner" --first "$opw" me)" "demo=false"

step "Update"
git clone -q /tmp/origin.git /tmp/new; cd /tmp/new; git config user.name t; git config user.email t@t.invalid
git commit -q --allow-empty -m "Next version"; git push -q origin main; cd
core-vijaya update -y | tee /tmp/update.txt; has "$(cat /tmp/update.txt)" "Update complete"
has "$(staff $live "$dev" me)" "demo=false centres=2"

step "An update that fails puts the old version and the data back"
good="$(git -C ~/core-vijaya/repo rev-parse HEAD)"; staff $live "$dev" patient Kept
# Changes the data first and fails afterwards: the worst case.
m=/tmp/new/backend/src/main/resources/db/migration
printf 'DROP TABLE patient.consent;\n' > $m/V900__breaks.sql; printf 'SELECT 1/0;\n' > $m/V901__fails.sql
git -C /tmp/new add -A; git -C /tmp/new commit -q -m "Broken version"; git -C /tmp/new push -q origin main
if core-vijaya update -y > /tmp/broken.txt 2>&1; then fail "the broken version was installed"; fi
tail -12 /tmp/broken.txt; has "$(cat /tmp/broken.txt)" "the old version and all data are back"
[ "$(git -C ~/core-vijaya/repo rev-parse HEAD)" = "$good" ] || fail "not the old version"
has "$(staff $live "$dev" find Kept)" VEC; status="$("$L/status.sh")"; ! grep FAIL <<<"$status" || fail "status after going back"
git -C /tmp/new revert --no-edit HEAD >/dev/null; git -C /tmp/new push -q origin main
core-vijaya update -y > /tmp/update.txt 2>&1 || { tail -30 /tmp/update.txt; fail "the repaired version"; }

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
echo '5 5 * * * /home/other/job.sh' > /tmp/c; crontab -l >> /tmp/c; echo '15 21 * * * $HOME/core-vijaya/repo/ops/backup.sh >> x 2>&1' >> /tmp/c; crontab /tmp/c
"$L/schedule.sh" on; crontab -l
[ "$(crontab -l | grep -c 'core-vijaya/repo/ops/backup.sh')" = 1 ] || fail "double backup job"
has "$(crontab -l)" /home/other/job.sh
[ "$(crontab -l | grep -c '# core-vijaya:core-vijaya$')" = 3 ] || fail "automatic jobs"
"$L/security.sh" | tee /tmp/sec.txt; grep -q "ok    no sample organisation" /tmp/sec.txt && grep -q "ok    every login needs the phone code" /tmp/sec.txt || fail "security check"
step "One system on a server that never had a live one"
sed -i 's/^CORE_VIJAYA_ENVIRONMENT=.*/CORE_VIJAYA_ENVIRONMENT=demo/' ~/core-vijaya/config/core-vijaya.env
mv ~/core-vijaya/previous-live-system /tmp/; rm ~/core-vijaya/config/organisation.env
CORE_VIJAYA_DEFAULTS=1 core-vijaya one-system | tail -8
read -r dev pw < <(first ~/core-vijaya/secrets/onboarding/vijaya-logins-*.txt "Developer: full access")
has "$(staff $live "$dev" --first "$pw" patient First)" "patient registered: VEC000001"

step "INSTALLATION TEST PASSED"
