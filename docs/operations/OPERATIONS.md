# core-vijaya operations guide

All commands run as the server user (`coreneha`, uid 1000) from `~/core-vijaya/repo`. Commands marked **sudo** change the host.


## Updating (the normal way)

```bash
sudo ln -sf ~/core-vijaya/repo/ops/core-vijaya /usr/local/bin/core-vijaya   # once
core-vijaya check     # is there an update, and what does it change
core-vijaya update    # backup, download, build, restart, check
```

A failed build changes nothing. If the new version does not start, the old version and the data come back by themselves; the reason is in `~/core-vijaya/state/failed-update.log`.

## 1. Services and addresses

| Service | Container | Reachable at | Notes |
|---|---|---|---|
| Gateway (nginx 1.30.6) | `core-vijaya-gateway-1` | 127.0.0.1:18400 | Public through Caddy at `https://<address>/core-vijaya` |
| Identity (Keycloak 26.8.1) | `core-vijaya-keycloak-1` | via gateway `/core-vijaya/auth/`; admin console 127.0.0.1:18480 only | Admin console and master realm refused publicly |
| Database (PostgreSQL 18.6) | `core-vijaya-postgres-1` | internal network only | Databases `core_vijaya`, `keycloak`; volume `core-vijaya_pgdata` |

Memory limits: postgres 1536 MB, keycloak 1280 MB, gateway 128 MB (backend 1536 MB when added).

## 2. First installation

```bash
ops/init-config.sh https://<address>/core-vijaya   # domain name, or the IP address on a demo server
ops/gen-secrets.sh
ops/preflight.sh
ops/cn up -d --build
ops/status.sh
sudo -v && ops/caddy-init.sh           # new server only: first Caddyfile with HTTPS
sudo -v && ops/caddy-route.sh add      # sudo: publishes the route
ops/first-people.sh                    # owner, second approver, developer
ops/vijaya-setup.sh                    # organisation and first logins
ops/schedule.sh on                     # nightly backup, restore test, health check
```

## 3. Administration access (SSH tunnel)

From your own computer:

```bash
ssh -L 18480:127.0.0.1:18480 coreneha@<address>
```

Then open `http://localhost:18480/core-vijaya/auth/admin/`. The temporary Keycloak administrator is `core-vijaya-bootstrap-admin`; its password is in `~/core-vijaya/secrets/keycloak_bootstrap_admin_password` (read it on the server with `cat`, never paste it into chat or tickets). Replace this temporary account with a named administrator account with MFA, then delete the temporary one.

## 4. Logs

```bash
ops/cn logs --since 30m gateway      # JSON access log: path only, no query strings
ops/cn logs --since 30m keycloak     # JSON
ops/cn logs --since 30m postgres
```

Docker keeps at most 5 × 20 MB per container (local log driver).

## 5. Backup and restore

```bash
core-vijaya backup          # now; also every night
core-vijaya restore-test    # restores the newest backup into a throwaway container; also every Sunday
core-vijaya offsite         # encrypted copies outside this server
core-vijaya offsite key     # recovery key: keep it on paper, away from the server
core-vijaya restore         # REPLACES the data; asks first and makes a safety backup
core-vijaya schedule show   # the automatic jobs
```

**The server is lost.** You need the recovery key and the place of the copies.

1. New Ubuntu server with Docker and Caddy, same user name (uid 1000). Install the system (section 2).
2. Write the same place into `core-vijaya offsite`, but first put the recovery key from paper into `~/core-vijaya/secrets/offsite_recovery_key`.
3. `core-vijaya offsite fetch`, then `core-vijaya restore <folder shown>`. Keys and address of the new server are written into the restored data.

With a downloaded file instead: `gpg -d file.tar.gpg | tar -x -C <empty folder>`, then `restore` with the folder in `backups/`.

## 6. Update and rollback

```bash
cd ~/core-vijaya/repo
git fetch && git log --oneline HEAD..origin/main    # review what changes (once a remote exists)
ops/backup.sh                                        # always back up first
git pull --ff-only
ops/preflight.sh && ops/cn up -d --build && ops/status.sh
```

Rollback: `git checkout <previous commit>` then `ops/cn up -d --build`. If a database migration ran (from increment 2 on), restore the pre-update backup as in section 5; migrations are forward-only.

## 7. Moving to another server or domain

Another address on this server: add an A record for the domain with this server's address, then

```bash
core-vijaya address https://your-domain/vijaya
```

Data and logins stay. If anything fails, it goes back to the old address by itself. Another server: see "The server is lost" in section 5.

## 8. Removing the public route

```bash
sudo -v && ops/caddy-route.sh remove
```

## 9. Stop and start

```bash
ops/cn stop      # data stays in the volume
ops/cn up -d
```

`ops/cn down -v` would delete the database volume. Never run it on a server with data you need.

## 10. Making the GitHub repository private

The server downloads updates from GitHub without a login, which works only for a public repository. Order:

1. On the server: `ssh-keygen -t ed25519 -N '' -f ~/.ssh/github_core_vijaya && cat ~/.ssh/github_core_vijaya.pub`
2. GitHub, repository, Settings, Deploy keys, Add: paste that line, read-only.
3. On the server:

```bash
git -C ~/core-vijaya/repo config core.sshCommand "ssh -i ~/.ssh/github_core_vijaya -o IdentitiesOnly=yes"
git -C ~/core-vijaya/repo remote set-url origin git@github.com:coreeyegroup/core-vijaya.git
core-vijaya check
```

4. If the check works: GitHub, Settings, Danger zone, Change visibility, Private.
