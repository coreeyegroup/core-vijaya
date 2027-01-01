# shellcheck shell=bash
# Shared paths for core-vijaya operations scripts (sourced, not executed).
# The installation is the folder that holds this copy of the repository: ~/core-vijaya for the test
# system, ~/core-vijaya-live for the live one. Each has its own config, secrets, backups and state.
CN_REPO="$(dirname "$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")")"
CN_ROOT="$(dirname "$CN_REPO")"
CN_INSTANCE="$(basename "$CN_ROOT")"
CN_CONFIG_DIR="$CN_ROOT/config"
CN_ENV="$CN_CONFIG_DIR/core-vijaya.env"
CN_SECRETS="$CN_ROOT/secrets"
CN_BACKUPS="$CN_ROOT/backups"
CN_STATE="$CN_ROOT/state"
CN_SECRET_NAMES="pg_superuser_password core_vijaya_owner_password core_vijaya_app_password keycloak_db_password keycloak_bootstrap_admin_password oidc_staff_client_secret oidc_provisioner_client_secret"

cn_load_env() {
  [ -f "$CN_ENV" ] || { echo "core-vijaya: missing $CN_ENV (run ops/init-config.sh)" >&2; exit 1; }
  # Settings of another installation may be in the surroundings (live-install.sh runs from the test system).
  unset CORE_VIJAYA_ENVIRONMENT CORE_VIJAYA_PUBLIC_BASE_URL CORE_VIJAYA_BASE_PATH CORE_VIJAYA_HTTP_PORT CORE_VIJAYA_KC_ADMIN_PORT \
    CORE_VIJAYA_DICOM_PORT CORE_VIJAYA_DICOM_BIND CORE_VIJAYA_NET_INTERNAL CORE_VIJAYA_NET_EDGE
  set -a; . "$CN_ENV"; set +a
}
cn_log() { printf '%s %s\n' "$(date -u +%FT%TZ)" "$*"; }
# Host part of the public address (a domain name or an IPv4 address).
cn_public_host() { local h="${CORE_VIJAYA_PUBLIC_BASE_URL#*://}"; h="${h%%/*}"; printf '%s' "${h%%:*}"; }
cn_is_ipv4() { [[ "$1" =~ ^([0-9]{1,3}\.){3}[0-9]{1,3}$ ]]; }
cn_live() { [ "${CORE_VIJAYA_ENVIRONMENT:-demo}" = production ]; }
cn_kind() { if cn_live; then echo "LIVE system"; else echo "test system"; fi; }
# One value in a KEY=value file: replaced, or added. The value must not contain a line break.
cn_set() {
  local file="$1" key="$2" value="$3" tmp
  [ -f "$file" ] || { ( umask 077; : > "$file" ); }
  tmp="$(mktemp "$file.XXXX")"
  grep -v "^$key=" "$file" > "$tmp" || true
  printf '%s=%s\n' "$key" "$value" >> "$tmp"
  chmod 600 "$tmp"; mv "$tmp" "$file"
}
cn_mark() { mkdir -p "$CN_STATE"; date +%s > "$CN_STATE/$1"; }
# Hours since a cn_mark, or nothing if it never happened.
cn_age_hours() { [ -s "$CN_STATE/$1" ] && echo $(( ( $(date +%s) - $(cat "$CN_STATE/$1") ) / 3600 )) || true; }
# No standard input: docker would take the answer to the next question.
cn_sql() { "$CN_REPO/ops/cn" exec -T postgres psql -U postgres -d "$1" -v ON_ERROR_STOP=1 -At -c "$2" </dev/null; }
cn_latest_backup() { find "$CN_BACKUPS" -mindepth 1 -maxdepth 1 -type d -name '20*Z' 2>/dev/null | sort | tail -1; }
# "-e KEY=value" options in the array CN_ENV_OPTIONS for every line of a settings file (names only from our own files).
cn_env_options() {
  local line; CN_ENV_OPTIONS=()
  while IFS= read -r line || [ -n "$line" ]; do
    if [[ "$line" =~ ^CORE_VIJAYA_[A-Z0-9_]+= ]]; then CN_ENV_OPTIONS+=(-e "$line"); fi
  done < "$1"
}
