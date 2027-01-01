# Vijaya Eye Clinic, Phase 6: live system and security

Status: built; the owner checks everything together after Phase 8. Date: 2027-01-01.

| Need | Command | When |
|---|---|---|
| Install the live system | `core-vijaya live-install` | once |
| First logins | `core-vijaya-live logins` | once, then delete the file |
| Copies outside the server | `core-vijaya-live offsite` | when a place is chosen |
| One encrypted file to take home | `core-vijaya-live offsite file` | any time |
| Alerts on the phone | `core-vijaya-live alerts` | when wanted |
| Security check | `core-vijaya-live security`, then `security fix` | now, and monthly |
| Own domain | `core-vijaya-live address https://your-domain/vijaya` | when bought |
| Replace data with a backup | `core-vijaya-live restore` | emergency only |

`core-vijaya` is the test system, `core-vijaya-live` the live one. All commands exist for both.

## Open, and what happens until it is answered

| Open | Until then |
|---|---|
| Domain | live runs on the IP address |
| Place for backups outside Hostinger | backups stay on the server; take a file home every week |
| Names of owner and second approver | names that can be changed on the screen |
| Registered company name | "Vijaya Eye Clinic"; change it in the company details |
| Real prices | the live price list is empty, so nobody is billed a sample price |
| GitHub repository is public | no patient data or keys are in it; see OPERATIONS.md, section 10, to make it private |

## Check later

1. Sign in to the live system as owner and developer; no "DEMONSTRATION" sign is shown.
2. Run `core-vijaya-live security` and go through the open points.
3. Take one backup file home and read the recovery key from paper.
4. Update the test system, try it, then the live system.
