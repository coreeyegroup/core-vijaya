# Vijaya Eye Clinic, Phase 3: access levels and branch switch

Status: built; the owner checks everything together after Phase 8. Date: 2027-01-01.

Screen: **Organisation -> Staff and access**.

| Level | Login | Can switch on and off | At |
|---|---|---|---|
| 1 | Developer, owner, standby approver | administrator, manager, all staff, medical notes (view only) | every branch |
| 2 | Administrator | manager, doctor, accounts, OT nurse, reception, optometrist, counselling | branches where they are administrator |
| 3 | Manager | reception, optometrist, counselling | branches where they are manager |
| 4 | Everybody else | nothing | - |

- **Add staff**: details, branches and roles in one form; the login and one-time password are created at once.
- **Last day**: temporary cover ends by itself.
- **Leaver**: switches every branch off and closes the login.
- **Menus**: daily screens first; set-up screens under "More set-up screens".
- **Surgery bookings** are visible to administrators and managers under Centre activity, without diagnosis and notes.

The sample administrator now has one switch per branch instead of the whole city. A new branch is switched on for them by the developer or owner.

## Check later

1. Administrator: switch "Reception Vijayanagar" on at Nagadevanahalli; that login sees the second branch on the next click.
2. Manager: cannot change the administrator, a doctor, or the other branch.
3. Add staff, sign in with the one-time password, then use Leaver; the login stops working.
