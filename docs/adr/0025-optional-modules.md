# ADR-0025: Optional modules, switched on one by one

- Status: Accepted
- Date: 2027-01-03

**Context.** The clinic may later sell medicines and glasses, run its own lab or imaging, and work with insurers. Nobody has decided when. The opening must not wait for it, and staff must not see menus that they cannot use.

**Decision.**
1. **Everything is installed, the extras are off.** `core-vijaya module <name> on` licenses the module and makes its department, jobs, roles and store at both branches. `off` hides it; nothing that was written is deleted, and `on` brings it back.
2. **The owner gives the new jobs** under Staff and access, like every other job. A switch gives nobody a right, except that the developer, owner and administrator can give the new roles, and the owner keeps the item and test lists.
3. **Purchase orders need two people.** Who writes an order cannot approve it, whatever roles the person has. Goods can still be received without an order, because a small shop buys across the counter.
4. **Insurance claims are followed, not booked.** A claim has steps, amounts and a date to look again. Money is collected on the bill only. Two places for the same money would disagree one day.
5. **Reminders are sent by a person**, from the clinic's own phone; the system writes the text and remembers who was reminded. Without the patient's consent there is no send button, and the server refuses it too. The text names no illness. While practising, no message opens: a test number can belong to a stranger.
6. **Allergies are always on**, for every branch, and "no known allergy" is an answer of its own: an empty field must not look like a safe patient.
7. **Medicine warnings inform, the doctor decides.** They compare common generic names with the patient's allergies and a few conditions. The list is in one file (`frontend/src/pages/clinic/medicineWarnings.ts`).

**Limits.** The warnings know no brand names, no doses and no effects between medicines; that needs a licensed medicine database. **The clinic's doctor must read and approve the list before anybody relies on it.** Message providers, online payment, ABHA and eye machines need an account, a contract or a device of the clinic; they are not built.
