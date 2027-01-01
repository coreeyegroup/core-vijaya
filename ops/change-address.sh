#!/usr/bin/env bash
# Moves this installation to another web address: from the IP address to a domain, or to another domain.
#   address https://clinic.example.in/vijaya
# Data, logins and passwords stay. Everybody signs in again. The old address stops working.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
cn="$CN_REPO/ops/cn"
CF=/etc/caddy/Caddyfile

# The identity server keeps the allowed addresses and the client keys in its own database.
identity() {
  local url="$CORE_VIJAYA_PUBLIC_BASE_URL" base="$CORE_VIJAYA_BASE_PATH"
  # Keys go in through standard input, not the command line.
  { printf "\\set staff '%s'\n\\set prov '%s'\n" "$(cat "$CN_SECRETS/oidc_staff_client_secret")" "$(cat "$CN_SECRETS/oidc_provisioner_client_secret")"
    cat <<'SQL'
update client set root_url = :'url', base_url = :'url' || '/', secret = :'staff' where client_id = 'core-vijaya-staff';
update client set secret = :'prov' where client_id = 'core-vijaya-provisioner';
update redirect_uris set value = :'url' || '/api/login/oauth2/code/keycloak' where client_id in (select id from client where client_id = 'core-vijaya-staff');
update client_attributes set value = :'url' || '/##' || :'url' || '/signed-out'
  where name = 'post.logout.redirect.uris' and client_id in (select id from client where client_id = 'core-vijaya-staff');
update client_attributes set value = 'http://backend:8080' || :'base' || '/api/logout/connect/back-channel/keycloak'
  where name = 'backchannel.logout.url' and client_id in (select id from client where client_id = 'core-vijaya-staff');
SQL
  } | "$cn" exec -T postgres psql -v ON_ERROR_STOP=1 -q -U postgres -d keycloak -v url="$url" -v base="$base"
}
has_route() { [[ "$("$CN_REPO/ops/caddy-route.sh" show)" == *BEGIN* ]]; }
if [ "${1:-}" = --database-only ]; then identity; exit 0; fi

url="${1:-}"; url="${url%/}"
[ -n "$url" ] || { echo "Address now: $CORE_VIJAYA_PUBLIC_BASE_URL"; echo "Change it:   $CN_INSTANCE address https://your-domain/name"; exit 0; }
[[ "$url" =~ ^https://[A-Za-z0-9.-]+/[A-Za-z0-9._-]+$ ]] || { echo "write it like https://your-domain/vijaya" >&2; exit 1; }
[ "$url" != "$CORE_VIJAYA_PUBLIC_BASE_URL" ] || { echo "that is the address already"; exit 0; }
old="$CORE_VIJAYA_PUBLIC_BASE_URL"; old_base="$CORE_VIJAYA_BASE_PATH"
host="${url#https://}"; host="${host%%/*}"; base="/${url##*/}"

# Without this the certificate would fail after the change, with the clinic already moved.
if ! cn_is_ipv4 "$host" && [ "${CORE_VIJAYA_SKIP_DNS_CHECK:-}" != 1 ]; then
  seen="$(getent ahostsv4 "$host" | awk '{print $1}' | sort -u | paste -sd' ' || true)"; mine="$(hostname -I)"
  found=0; for a in $seen; do case " $mine " in *" $a "*) found=1;; esac; done
  [ "$found" = 1 ] || { echo "$host points to '${seen:-nothing}', not to this server ($mine)."; echo "At your domain seller add an A record for $host with this server's address, wait up to an hour, and try again. Nothing changed." >&2; exit 1; }
fi
[ -n "${CORE_VIJAYA_DEFAULTS:-}" ] || { read -r -p "Move the $(cn_kind) from $old to $url? About 2 minutes without service. [y/N] " a; [[ "$a" =~ ^[Yy]$ ]] || { echo "Nothing changed."; exit 0; }; }

mkdir -p "$CN_STATE"; touch "$CN_STATE/maintenance"
CORE_VIJAYA_LOCAL_ONLY=1 "$CN_REPO/ops/backup.sh" | tail -1
apply() { cn_set "$CN_ENV" CORE_VIJAYA_PUBLIC_BASE_URL "$1"; cn_set "$CN_ENV" CORE_VIJAYA_BASE_PATH "$2"; cn_load_env; }
back() {
  rm -f "$CN_STATE/maintenance"
  echo "The change did not work; going back to $old" >&2; trap - ERR; set +e
  apply "$old" "$old_base"; [ "$base" = "$old_base" ] || "$cn" build; identity; "$cn" up -d --wait --wait-timeout 420; "$cn" restart keycloak backend gateway
  has_route || "$CN_REPO/ops/caddy-route.sh" add; exit 1
}
trap back ERR

# The new site first, so its certificate is ready.
if ! grep -qE "^[^#]*(^|[[:space:],/])${host//./\\.}([[:space:],{]|$)" "$CF"; then
  tmp="$(mktemp)"; cat "$CF" > "$tmp"
  printf '\n%s {\n\thandle {\n\t\trespond "Server is running" 200\n\t}\n}\n' "$host" >> "$tmp"
  sudo caddy validate --config "$tmp" --adapter caddyfile >/dev/null 2>&1
  sudo cp -a "$CF" "$CF.before-address.$(date +%Y%m%d%H%M%S)"; sudo install -m 644 -o root -g root "$tmp" "$CF"; rm -f "$tmp"
  sudo systemctl reload caddy
fi
cn_log "waiting for the certificate of $host (up to 2 minutes)"
ok=0; for _ in $(seq 1 24); do curl -s -o /dev/null --max-time 5 "https://$host/" && { ok=1; break; }; sleep 5; done
if [ "$ok" != 1 ]; then echo "no trusted certificate for $host yet" >&2; false; fi
if has_route; then "$CN_REPO/ops/caddy-route.sh" remove | tail -1; fi
apply "$url" "$base"
[ "$base" = "$old_base" ] || "$cn" build
"$cn" stop gateway backend keycloak; identity
"$cn" up -d --wait --wait-timeout 420
"$CN_REPO/ops/caddy-route.sh" add | tail -2
trap - ERR; rm -f "$CN_STATE/maintenance"
echo "Moved. New address: $url/staff/"
