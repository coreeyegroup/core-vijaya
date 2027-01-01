# shellcheck shell=bash
# Shared paths for core-vijaya operations scripts (sourced, not executed).
CN_ROOT="${CN_ROOT:-$HOME/core-vijaya}"
CN_REPO="$CN_ROOT/repo"
CN_CONFIG_DIR="$CN_ROOT/config"
CN_ENV="$CN_CONFIG_DIR/core-vijaya.env"
CN_SECRETS="$CN_ROOT/secrets"
CN_BACKUPS="$CN_ROOT/backups"
CN_SECRET_NAMES="pg_superuser_password core_vijaya_owner_password core_vijaya_app_password keycloak_db_password keycloak_bootstrap_admin_password oidc_staff_client_secret oidc_provisioner_client_secret"

cn_load_env() {
  [ -f "$CN_ENV" ] || { echo "core-vijaya: missing $CN_ENV (run ops/init-config.sh)" >&2; exit 1; }
  set -a; . "$CN_ENV"; set +a
}
cn_log() { printf '%s %s\n' "$(date -u +%FT%TZ)" "$*"; }
# Host part of the public address (a domain name, or an IPv4 address on a demo server).
cn_public_host() { local h="${CORE_VIJAYA_PUBLIC_BASE_URL#*://}"; h="${h%%/*}"; printf '%s' "${h%%:*}"; }
cn_is_ipv4() { [[ "$1" =~ ^([0-9]{1,3}\.){3}[0-9]{1,3}$ ]]; }
