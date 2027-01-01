# Vijaya Eye Clinic, Phase 1: agreed plan and organisation

Status: built with sample logins; awaiting the owner's check. Date: 2027-01-01.

## Organisation

Vijaya Eye Clinic > Karnataka > Bengaluru > two branches: **VJN** Vijayanagar, **NDH** Nagadevanahalli.
It is a separate organisation (tenant `vijaya`). The demonstration group is not changed. One patient ID across both
branches; each branch has its own price list, bill numbers, staff and day close.

Departments: Management, Reception, Optometry, Doctor consultation, Counselling, Accounts. Operation theatre: both branches.
Licensed modules: eye care and billing. All others stay installed and can be switched on with `ops/tenant.sh`.

## Logins

| Level | Login | Branches | Does | May ask to give (somebody else approves) |
|---|---|---|---|---|
| 1 | Developer | all | every permission, including patient records | every role |
| 1 | Owner | all | administrator's view, organisation, people, access | every role |
| 1 | Standby approver | all | second approval and recovery; no patients or money | every role |
| 2 | Administrator | all Bengaluru branches | operations, staff, prices, approves discounts and day close | manager and all staff |
| 3 | Branch manager | one or more | reception work, discounts, reports | reception, optometrist, counselling at own branch |
| 4 | Reception, optometrist, doctor, counselling, OT nurse, accounts | one or more | own job | nobody |

Any person can hold a job at one branch, at both, or a different job at each, with one login. Nobody approves their own
access, discount or day close.

## Assumptions to confirm

1. Surgery: answered, available at both branches (PHASE-2.md).
2. Medical notes for the administrator: answered, an option per person and branch (PHASE-2.md).
3. The registered company name, Nagadevanahalli's address and timings, staff numbers and real prices are not known yet; sample values are used.
4. Real data is never entered here: `ops/demo-reset.sh` erases every organisation on a demonstration server.

## Not in this phase (the first three were built in Phase 3, see PHASE-3.md)

- One-step ON/OFF branch switch, and access given without a second approval within the levels above (Phase 3).
- A manager creating or disabling logins: withheld, because today that right would also cover an administrator posted at the branch (Phase 3).
- Administrator's view of counselling and surgery bookings: they are part of the clinical record today (Phase 3).
- Discount requests by counselling; refunds (Phase 5).

## Check on the server

1. `ops/vijaya-setup.sh` ends with "setup complete".
2. Reception Vijayanagar sees only Vijayanagar and no clinical findings.
3. "Doctor both branches" can switch **Working centre** between the two branches.
4. The Administrator sees both branches; Accounts cannot search patients.
5. The demonstration group looks the same as before.
