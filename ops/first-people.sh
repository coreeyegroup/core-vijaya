#!/usr/bin/env bash
# The first three people of the clinic, for config/organisation.env (read by ops/vijaya-setup.sh): owner, second
# approver and developer. Every answer has a default and can be changed later on the screens.
# CORE_VIJAYA_DEFAULTS=1 asks nothing.
set -euo pipefail
. "$(dirname "$(readlink -f "$0")")/lib.sh"
PEOPLE="$CN_CONFIG_DIR/organisation.env"; umask 077; mkdir -p "$CN_CONFIG_DIR"
ask() { # variable, question, default
  local cur answer=""; cur="$( [ -f "$PEOPLE" ] && sed -n "s/^$1=//p" "$PEOPLE" || true)"; cur="${cur:-${!1:-$3}}"
  [ -n "${CORE_VIJAYA_DEFAULTS:-}" ] || read -r -p "  $2 [$cur]: " answer
  cn_set "$PEOPLE" "$1" "${answer:-$cur}"
}
echo "Press Enter to accept the answer in brackets."
ask CORE_VIJAYA_LIVE_COMPANY "Registered company name (printed on bills)" "Vijaya Eye Clinic"
ask CORE_VIJAYA_LIVE_OWNER_GIVEN "Owner, first name" "Vijaya"
ask CORE_VIJAYA_LIVE_OWNER_FAMILY "Owner, last name" "Owner"
ask CORE_VIJAYA_LIVE_OWNER_EMAIL "Owner, email" "owner@vijaya.invalid"
ask CORE_VIJAYA_LIVE_DEVELOPER_GIVEN "Developer, first name" "System"
ask CORE_VIJAYA_LIVE_DEVELOPER_FAMILY "Developer, last name" "Developer"
ask CORE_VIJAYA_LIVE_DEVELOPER_EMAIL "Developer, email" "developer@vijaya.invalid"
ask CORE_VIJAYA_LIVE_STANDBY_GIVEN "Second approver (a trusted person), first name" "Second"
ask CORE_VIJAYA_LIVE_STANDBY_FAMILY "Second approver, last name" "Approver"
ask CORE_VIJAYA_LIVE_STANDBY_EMAIL "Second approver, email" "standby@vijaya.invalid"
ask CORE_VIJAYA_LIVE_SAMPLE_PRICES "Start with the sample price list? yes or no" "no"
