# ADR-0019: Access levels and the branch switch

- Status: Accepted by the owner (requested 2027-01-01)
- Date: 2027-01-01

**Context.** In a small hospital people move between two branches. Requesting and approving every change by two people (IAM-02) is too slow for everyday staffing, and the owner asked for an ON/OFF switch used by the person one level above.

**Decision.**
1. `iam.role_may_give` says which role gives which others. The holder can switch those roles on or off, with immediate effect, at the branches where they hold their own role. Organisations without rows keep the two-person rule unchanged.
2. Limits checked on the server: nobody changes their own access; nobody changes a person holding a senior role they could not give; a leaver's login is closed only by somebody who gives all of that person's access.
3. The developer role is given by nobody in one step. It, and every role version, still needs two people.
4. Each switch is one `CENTRE` assignment (`direct = true`), so one login can hold any mix of roles and branches. The matching posting is opened and closed with it.
5. Every change is audited and listed on the screen for 30 days; changes to managers and administrators are marked. There is no message to the owner yet; that comes with notifications.
6. `eye.surgery.list` shows surgery bookings without diagnosis and notes, for managers and administrators.

**Consequences.** One compromised administrator login can change staff access at its branches without a second person; two-step login and the change list are the controls. Nobody can approve their own discount or day close, as before, even with both roles.
