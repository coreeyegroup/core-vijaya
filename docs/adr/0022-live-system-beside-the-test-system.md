# ADR-0022: Live system beside the test system

- Status: Partly replaced by ADR-0023: there is one system again. Accepted (the owner asked that open answers never stop the work; every choice below can be changed later)
- Date: 2027-01-01
- Replaces: the "domain name only" rule of ADR-0016, decision 2 and its first condition

**Context.** Real work must start clean, and staff still need a place to practise and to try each new version. A domain, a place for backups outside Hostinger and the real names were not available when this was built.

**Decision.**
1. **Two installations on one server.** `~/core-vijaya` stays the test system. `~/core-vijaya-live` is the live one, with its own copy of the program, database, logins, keys, backups, networks, ports and web path. The folder name is the installation name. Updates go to the test system first, then to the live one.
2. **Live starts empty**: two branches, departments, positions and roles; three people (owner, second approver, developer); no sample people, patients or prices. The application marks the organisation as real, and the sample commands refuse to run there.
3. **An IP address is allowed for live work.** The connection is encrypted with a trusted certificate. `address` moves the system to a domain later without losing data.
4. **Backups**: every night on the server (14 days), and encrypted outside it with restic if set up (14 days, 8 weeks, 12 months). Without that, `offsite file` gives one encrypted file to take home. Backups are encrypted before they leave. Only the recovery key opens them.
5. **A backup counts only if it can be restored**: every Sunday the newest one is restored into a throwaway database and compared with the numbers noted at backup time. `restore` refuses test data in the live system and the other way round.
6. **Monitoring** is a script in cron, not another server: services, web address, sign-in, certificate, disk, memory, age of backups. Alerts go to ntfy, Telegram or a webhook and hold no patient or staff data. An outside watcher can notice when the whole server is down.
7. **Nothing optional blocks.** `security` lists what is open and `security fix` asks before each change.
8. **Installation test**: every change installs both systems on a real machine in GitHub Actions and checks sign-in with the authenticator, backup, copy outside, restore, address change, login reset, update and alerts.

**Consequences and limits.**
- One server is one point of failure. If it is lost, the live system is rebuilt from the copy outside; without such a copy the data is lost.
- Whoever controls the server account can delete the copies outside as well, except where the storage protects them (S3 object lock, or an append-only account).
- The disk of the server is not encrypted by us; the provider could technically read it.
- Images of the imaging module are not in the backup. The module is off for Vijaya.
- Two systems need about 8 GB memory together; the server has 16 GB.
