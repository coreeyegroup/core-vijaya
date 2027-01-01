# Vijaya Eye Clinic, Phase 6: live system and security

Status: built; the owner checks everything together after Phase 8. Date: 2027-01-01.

| Need | Command | When |
|---|---|---|
| First logins | `core-vijaya logins` | once, then delete the file |
| Copies outside the server | `core-vijaya offsite` | when a place is chosen |
| One encrypted file to take home | `core-vijaya offsite file` | any time |
| Alerts on the phone | `core-vijaya alerts` | when wanted |
| Security check | `core-vijaya security`, then `security fix` | now, and monthly |
| Own domain | `core-vijaya address https://your-domain/vijaya` | when bought |
| Replace data with a backup | `core-vijaya restore` | emergency only |

Since 2 January 2027 there is one system (ONE-SYSTEM.md, ADR-0023).

## Open, and what happens until it is answered

| Open | Until then |
|---|---|
| Domain | the system runs on the IP address |
| Place for backups outside Hostinger | backups stay on the server; take a file home every week |
| Names of owner and second approver | names that can be changed on the screen |
| Registered company name | "Vijaya Eye Clinic"; change it in the company details |
| Real prices | the price list is empty, so nobody is billed a sample price |
| GitHub repository is public | no patient data or keys are in it; see OPERATIONS.md, section 10, to make it private |

## Check later

1. Sign in as owner and developer; no TEST band is shown.
2. Run `core-vijaya security` and go through the open points.
3. Take one backup file home and read the recovery key from paper.
4. Update outside clinic hours.
