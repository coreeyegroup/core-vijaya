#!/usr/bin/env bash
# Creates the live config (from the example), sets the public address and checks it.
#   ops/init-config.sh https://<address>/core-vijaya    first time, or to change the address
#   ops/init-config.sh                                  check the existing config
# Other settings in an existing config are never changed.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
umask 077
url="${1:-}"; url="${url%/}"
mkdir -p "$CN_CONFIG_DIR"
if [ -f "$CN_ENV" ]; then cn_log "kept existing $CN_ENV"; else cp "$CN_REPO/deploy/config/core-vijaya.env.example" "$CN_ENV"; chmod 600 "$CN_ENV"; cn_log "created $CN_ENV"; fi
if [ -n "$url" ]; then
  [[ "$url" =~ ^https://[A-Za-z0-9.-]+(/[A-Za-z0-9._-]+)+$ ]] || { echo "not a valid address: $url (expected https://<address>/core-vijaya)" >&2; exit 1; }
  sed -i "s#^CORE_VIJAYA_PUBLIC_BASE_URL=.*#CORE_VIJAYA_PUBLIC_BASE_URL=$url#" "$CN_ENV"
  cn_log "public address set to $url"
fi
cn_load_env
host="$(cn_public_host)"
fail=0
case "$CORE_VIJAYA_PUBLIC_BASE_URL" in https://*) ;; *) echo "CORE_VIJAYA_PUBLIC_BASE_URL must start with https://"; fail=1;; esac
case "$CORE_VIJAYA_PUBLIC_BASE_URL" in *"$CORE_VIJAYA_BASE_PATH") ;; *) echo "CORE_VIJAYA_PUBLIC_BASE_URL must end with CORE_VIJAYA_BASE_PATH"; fail=1;; esac
case "$CORE_VIJAYA_BASE_PATH" in /*[!/]) ;; *) echo "CORE_VIJAYA_BASE_PATH must start with / and not end with /"; fail=1;; esac
case "$host" in ""|address-not-set) echo "set the public address: ops/init-config.sh https://<address>/core-vijaya"; fail=1;; esac
if cn_is_ipv4 "$host" && [ "$CORE_VIJAYA_ENVIRONMENT" != demo ]; then
  echo "an IP address is allowed only when CORE_VIJAYA_ENVIRONMENT=demo; use a domain name (ADR-0016)"; fail=1
fi
[ "$fail" = 0 ] && cn_log "config OK: $CORE_VIJAYA_PUBLIC_BASE_URL (ports 127.0.0.1:$CORE_VIJAYA_HTTP_PORT, admin 127.0.0.1:$CORE_VIJAYA_KC_ADMIN_PORT)"
exit "$fail"
