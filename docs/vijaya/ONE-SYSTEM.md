# One system: real and test patients together

Status: built; the owner checks everything together after Phase 8. Date: 2027-01-02. Reasons: ADR-0023.

| | Real | Test |
|---|---|---|
| Patient | `VEC000001` | `TEST000001` |
| Staff and login | `E10001` | `T10001` |
| Bill | `VJN/26-27/000001` | `TEST/VJN/26-27/000001` |
| Token | 1, 2, 3 | T1, T2, T3 |

| Need | How |
|---|---|
| Join the two earlier systems | `core-vijaya one-system`, once |
| Test logins and a day of test patients | `core-vijaya test-data` |
| Delete all test patients | `core-vijaya test-data clear` |
| Practise with your own login | account menu, **Practise with test patients**; **Back to real patients** ends it |
| A new test login | Staff and access, Add staff, tick **Test login, for practice** |

## Check later

1. Sign in as developer: no TEST band. Register a patient: the code starts with VEC.
2. Switch to test patients: the TEST band appears and the real patient cannot be found.
3. Sign in as a test receptionist (T...): only test patients, and no switch back.
4. Bill a test patient; the branch report of the real side does not change.
5. Print a test bill: the paper says TEST.
