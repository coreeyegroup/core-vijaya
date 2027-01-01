# ADR-0016: Own repository and server; IP address until a domain exists

- Status: Accepted; decision 2 and the first condition are replaced by ADR-0022
- Date: 2027-01-01

**Context.** The platform moved from the `core-neha` repository to `core-vijaya` (full history, from commit `215cc6b`). `core-neha` is reserved for a separate project, Neha Opticals, on the same server. Neither project has a domain yet, and `coreeye.in` is not used.

**Decision.**
1. Every internal name is `core-vijaya` (paths, containers, volumes, databases, realm, clients, cookies, Java packages). Earlier decision records use the new name too. An installation made under the old names cannot be updated in place.
2. The address is still one setting, `CORE_VIJAYA_PUBLIC_BASE_URL`, set with `ops/init-config.sh`. An IPv4 address is accepted only when `CORE_VIJAYA_ENVIRONMENT=demo`.
3. HTTPS stays mandatory: session cookies are `Secure` and staff type passwords. For an IP address, `ops/caddy-init.sh` asks Caddy for a Let's Encrypt certificate under the `shortlived` profile (about 6 days, renewed by Caddy).

**Conditions.**
- Synthetic demonstration data only while on an IP address. Real data needs a dedicated domain.
- Ports 80 and 443 stay open to the internet, or the certificate cannot be renewed.
- Neha Opticals needs its own host ports, Docker subnets and Compose project name, and should get its own hostname; on one address the two projects would share cookies.

**Moving to a domain.** Point DNS here, run `ops/init-config.sh https://<domain>/core-vijaya`, add the site in Caddy, rebuild, and update the Keycloak client addresses (or reload the demonstration with `ops/demo-reset.sh`, which imports them again).
