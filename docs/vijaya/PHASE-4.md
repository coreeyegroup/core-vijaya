# Vijaya Eye Clinic, Phase 4: the daily workflow

Status: built; the owner checks everything together after Phase 8. Date: 2027-01-01.

| Step | New |
|---|---|
| Reception | token slip, "Not paid" mark (optional), follow-ups due |
| Optometry | unchanged |
| Doctor | medicines row by row, print prescription, glasses prescription and summary, earlier visits at the other branch |
| Counselling, surgery | unchanged |
| Checkout | book the review in one step |

**Options of each branch** (Centres -> branch -> Edit details): fee before or after the doctor (now: after), reception may print prescriptions (now: no), note at the foot of papers (now: empty).

**Sample day** (test server only): `core-vijaya sample-day` adds 15 made-up patients, 7 at each branch and one who visits both. It works once a day, on a day without visits, with the sample logins.

## Still open

- The clinic's own paper forms, to match wording and order.
- Registration numbers of the doctors, needed on prescriptions.
- Medicines have no allergy or interaction check.
- A completed consultation cannot be corrected yet (Phase 5).

## Check later

1. Run the sample day. Sign in as reception, optometrist, doctor and counsellor of one branch and take a patient through to checkout.
2. Doctor at Nagadevanahalli: open "Lakshmi Two-Branches" and read the morning visit at Vijayanagar.
3. Print a token slip and a prescription on the clinic's own printers and check the size.
4. Administrator: set one branch to "Before the doctor" and see "Not paid" in the queue.
