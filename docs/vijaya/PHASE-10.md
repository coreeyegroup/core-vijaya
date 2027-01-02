# Phase 10: optional modules

Status: built, all switched off. Date: 2027-01-03. Reasons: ADR-0025.

Open the clinic first. Then switch on one module, use it for two weeks, and take the next.

| Module | Command | What comes with it |
|---|---|---|
| Reminders | `core-vijaya module messages on` | list for tomorrow, text ready for WhatsApp or SMS, a person presses Send |
| Insurance claims | `core-vijaya module insurance on` | insurers, approvals, claims, what to do today |
| Pharmacy | `core-vijaya module pharmacy on` | job Pharmacist, store, prescriptions, sales, stock, suppliers, purchase orders |
| Optical shop | `core-vijaya module optical on` | job Optical sales, store, spectacle orders, delivery |
| Optical lab | `core-vijaya module optical-lab on` | jobs for fitting and quality check, store |
| Laboratory | `core-vijaya module laboratory on` | jobs Lab technician and Pathologist, samples, results, reports |
| Imaging | `core-vijaya module imaging on` | jobs Radiographer and Radiologist, studies, reports |

`core-vijaya module` shows what is on. Write `off` in place of `on` to hide a module; its records stay.

After switching on: give the new jobs under **Staff and access**, and sign out and in again. Pharmacy, optical shop, laboratory and imaging also need their own lists (medicines, frames, tests) with prices before the first day.

Always on: **allergies** on the visit and the patient record, with warnings when a medicine does not fit.

## Before you rely on the medicine warnings

The clinic's doctor reads the groups in `frontend/src/pages/clinic/medicineWarnings.ts` and says yes or what to change. The warnings know no brand names and no effects between medicines.

## Before you switch on the pharmacy

A drug licence for the address, a registered pharmacist, and the GST rates of your medicines, checked by your accountant.

## Not built, because something of yours is needed first

| Wish | What is needed |
|---|---|
| Messages sent by themselves | an account at an SMS or WhatsApp provider, approved message texts |
| Online payment | an account at a payment company |
| ABHA check with the government | registration of the clinic and the program with ABDM |
| Effects between medicines | a licensed medicine database |
| Eye machines | maker and model of each machine |
| Online booking, patient app | domain with HTTPS, and your decision |

## Test list for each module

1. Reminders: a patient without consent has no WhatsApp button. With consent the text opens, and "Reminded" shows the time.
2. Insurance: approval asked, approved, claim sent, paid. Collect the payment on the bill with the payment type Insurance.
3. Pharmacy: the person who writes an order cannot approve it. Receive half of the goods: the order says "Partly received".
4. Optical shop: order, deliver, collect the balance.
5. Laboratory and imaging: order from the visit, write the result, another person approves the report.
6. Switch a module off: the menu is gone after signing in again. Switch it on: everything is back.
