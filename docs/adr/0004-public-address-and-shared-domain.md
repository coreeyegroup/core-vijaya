# ADR-0004: Public address: https://coreeye.in/core-vijaya (temporary, shared origin)

- Status: Superseded in part by ADR-0016 (server and address); written for the former core-neha server
- Original status: Accepted with conditions
- Date: 2026-11-04

All public URLs derive from one setting, `CORE_VIJAYA_PUBLIC_BASE_URL` (now `https://coreeye.in/core-vijaya`), and its path `CORE_VIJAYA_BASE_PATH` (`/core-vijaya`). No IP address appears in configuration. The existing Caddy forwards `/core-vijaya/*` (prefix kept) to 127.0.0.1:18400 through a marked block (`# CORE VIJAYA BEGIN/END`).

The gateway refuses the Keycloak admin console and master realm publicly; administration uses the localhost-only port through an SSH tunnel.

**Risk:** under a path, core-vijaya shares the browser origin `coreeye.in` with other applications on that host. Script running in any of them could act within a logged-in core-vijaya session.

**Conditions:**
1. Only synthetic demonstration data while on the shared origin.
2. Before any real patient or staff data, move to a dedicated hostname (for example `hms.<domain>`): change the two settings, rebuild the Keycloak image (its relative path is a build option), update DNS and the proxy.
3. Cookies are host-only, `Secure`, `HttpOnly`, `SameSite=Lax` and path-scoped to the base path.
