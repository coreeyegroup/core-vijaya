# ADR-0021: Corrections, refunds, GST papers, duplicate patients and recovery

- Status: Accepted (defaults chosen by the builder; GST and consent wording need the owner's accountant, doctor and lawyer)
- Date: 2027-01-01

**Decision.**
1. **Corrections** overwrite the values and keep both versions in `eyecare.record_correction` with the reason. Author and time of the first record stay. The audit list gets field names only, no medical content. Surgery advice is not changed while a surgery record exists, so note and surgery cannot name different eyes.
2. **Refunds**: request, approval by another person, money handed back. `billing.credit_note` holds the document. An approved credit lowers `net_amount`; more paid than due is the amount to return. A refund is a payment row with a minus sign, so reports and day close need no special case. The approval uses `billing.discount.approve`.
3. **Numbers** are `VJN/26-27/000001` and `VJN/C26-27/00001`. CGST rule 46(b) allows at most 16 characters; the earlier format had 18. Centre codes longer than four letters would exceed it again.
4. **GST papers** take their title from the lines and the branch GSTIN. A discount lowers value and tax in proportion. CGST and SGST in equal parts, because patients are treated at the branch; there is no IGST. HSN/SAC default is 9993 for exempt health services.
5. **Duplicate patients**: every module moves its own rows (`PatientRecordMover`) in one transaction. The closed record stays as a pointer. Both records as they were, and the moved ids, are stored in `patient.merge`, enough to undo by hand. A test fails if a new table with `patient_id` has no mover.
6. **Login resets** follow the access levels: only people whose whole access one may give. The server command covers developer and owner.
7. **Idle sign-out** runs in the browser, because screens refresh by themselves and keep the server session alive.
8. **Late entry**: `entered_late` visits carry the real date and stay in today's queue until closed. Bills and payments carry the day they are typed in, so a closed day never changes.

**Not done.** E-invoicing, GST return files, round-off, undo button for joined patients, Kannada forms.
