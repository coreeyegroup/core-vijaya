# ADR-0023: One system, with test patients inside it

- Status: Accepted (owner's decision, 2 January 2027)
- Date: 2027-01-02
- Replaces: decisions 1 and 2 of ADR-0022 (two installations). Backup, restore, monitoring and security of ADR-0022 stay.

**Context.** Two systems meant two addresses, two sets of logins and two updates: too much for a clinic with two branches. The owner wants one name, and test data that can be recognised by its code.

**Decision.**
1. **One installation**: `core-vijaya`, one address, one command. `core-vijaya one-system` joins the two earlier ones.
2. **The code shows the kind.** Patients `VEC000001` or `TEST000001`; staff `E10001` or `T10001`; bills `VJN/26-27/000001` or `TEST/VJN/26-27/000001`; tokens 1 or T1. Each kind has its own counter, so real bill numbers have no gaps. Codes given earlier stay.
3. **The code is not the safeguard; the database is.** Every row that belongs to a patient, or counts patients or money, carries a mark, set from the session when it is created. Row-level security shows a session either real or test rows, never both, and refuses to change the mark. Reports, day close and GST need no filter of their own.
4. **Who sees what.** A browser tab works with real patients until the person chooses "Practise with test patients" in the account menu. A test login (T) always works with test patients, whatever the browser sends.
5. **Practice never changes real things.** With test patients only the permissions marked `with_test_patients` count: patients, visits, surgery, bills. Prices, staff, access, branch details, stock and the audit trail are off.
6. **Visible**: a TEST band on every screen and every printed paper.
7. **`test-data`** makes the test logins and a day of test patients; `test-data clear` deletes all test patients in a session that cannot see real ones.
8. **An update that fails goes back by itself.** The web entrance closes, a backup is made, the new version starts; if it does not, the old programs and that backup return.

**Consequences and limits.**
- An update is not tried on a separate system first. The automatic tests on GitHub, decision 8 and updating outside clinic hours take that place. With many more branches, or outside developers, a separate test system is worth it again; the scripts still work from any folder name.
- Price list, staff and branch settings are shared: practice uses the real prices.
- The audit trail holds both kinds, as it must; test patients are recognised there by their code.
- The TEST band is on the first page of a printed paper. The code is in the heading too.
- A sample-only installation (`CORE_VIJAYA_ENVIRONMENT=demo`) still works for development. Backups of one kind are refused by the other.
