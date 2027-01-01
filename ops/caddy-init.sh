#!/usr/bin/env bash
# New server only: writes the first Caddyfile, with HTTPS for the configured public address.
# Domain name: Caddy's normal automatic certificate. IPv4 address (demo only): a trusted
# Let's Encrypt certificate under the "shortlived" profile, renewed by Caddy (ADR-0016).
# Refuses if the Caddyfile already serves anything other than Caddy's stock welcome page.
# Then publish the application with ops/caddy-route.sh add.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
cn_load_env
CF="${CN_CADDYFILE:-/etc/caddy/Caddyfile}"
host="$(cn_public_host)"
[ -n "$host" ] && [ "$host" != address-not-set ] || { echo "set the public address first: ops/init-config.sh" >&2; exit 1; }

# The stock file holds one ":80" site with "root" and "file_server"; anything more is somebody's work.
active="$(sed -e 's/#.*//' -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//' "$CF" 2>/dev/null | grep -v '^$' || true)"
if grep -qvxE ':80 \{|root \* /usr/share/caddy|file_server|\}' <<<"$active" && [ -n "$active" ]; then
  echo "refused: $CF already has its own sites; add a block for $host there by hand, then run ops/caddy-route.sh add" >&2; exit 1
fi

tmp="$(mktemp)"; trap 'rm -f "$tmp"' EXIT
if cn_is_ipv4 "$host"; then
  # Browsers send no server name for an IP address, so Caddy needs a default.
  printf '{\n\tdefault_sni %s\n}\n\n%s {\n\ttls {\n\t\tissuer acme {\n\t\t\tprofile shortlived\n\t\t}\n\t}\n' "$host" "$host" > "$tmp"
else
  printf '%s {\n' "$host" > "$tmp"
fi
printf '\thandle {\n\t\trespond "Server is running" 200\n\t}\n}\n' >> "$tmp"
caddy validate --config "$tmp" --adapter caddyfile >/dev/null 2>&1 || { echo "caddy rejected the new file; nothing changed" >&2; caddy validate --config "$tmp" --adapter caddyfile 2>&1 | tail -3 >&2; exit 1; }

bak="$CF.before-core-vijaya-init.$(date +%Y%m%d%H%M%S)"
[ ! -f "$CF" ] || { sudo cp -a "$CF" "$bak"; cn_log "backup: $bak"; }
sudo install -m 644 -o root -g root "$tmp" "$CF"
sudo systemctl reload caddy
cn_log "waiting for the HTTPS certificate of $host (up to 2 minutes)"
for _ in $(seq 1 24); do
  if [ "$(curl -s -o /dev/null -w '%{http_code}' --max-time 5 "https://$host/" || true)" = 200 ]; then cn_log "https://$host/ -> 200, certificate trusted"; exit 0; fi
  sleep 5
done
echo "no trusted certificate yet. Ports 80 and 443 must be open in both ufw and the provider's firewall." >&2
echo "Reason: sudo journalctl -u caddy --since '5 min ago' --no-pager | grep -i error | tail -5" >&2
exit 1
