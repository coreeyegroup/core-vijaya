# ADR-0018: Staff profiles, branch details and the update command

- Status: Accepted
- Date: 2027-01-01

**Context.** A login id alone did not say who a person is; branch details could not be changed on screen; an update needed six commands.

**Decision.**
1. The staff record (`workforce.person`) holds contact, professional and emergency details. Administrators (`workforce.person.manage` at a centre of the person) edit it; everybody edits their own contact details. Address, alternate phone and emergency contact are shown only to the person and to those administrators. Date of birth, identity numbers and bank details are not collected until payroll needs them.
2. The login id stays the employee number. Changing a name or email updates the login account too (`LoginDetailsSync`).
3. Centres have editable contact, address and tax details; one centre per organisation is marked main. Bills show them.
4. Medical notes for an administrator or manager are a separate view-only role (`VIJAYA_CLINICAL_VIEW`), given per person and branch by the developer or owner.
5. `ops/core-vijaya` is the only command an operator needs (`check`, `update`, `status`, `backup`, `logins`, `logs`). It builds before it restarts, so a failed build leaves the running version in place. Database changes only go forward: after a failed start, fix forward or restore the backup taken in step 1.
