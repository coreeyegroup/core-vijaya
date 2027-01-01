# ADR-0020: Daily workflow options per branch, patient papers and shared history

- Status: Accepted (defaults chosen by the builder; the owner may change each option)
- Date: 2027-01-01

**Context.** The clinic's own forms and payment order were not available yet. Both branches must work a full day, patients move between branches, and the pharmacy module is not licensed for Vijaya.

**Decision.**
1. Payment timing is a branch setting. Default: after the doctor. "Before" marks unpaid visits and never blocks care. Post-operative reviews are never marked.
2. Papers (token, prescription, glasses, summary) are pages of the application printed by the browser. The heading comes from the branch where the visit happened, the signature block from the doctor's staff record.
3. The patient's copy is its own read-only answer of the server. Clinical staff always open it. Reception opens it only where the branch switched it on (default off), without diagnosis and notes. Each opening is audited.
4. Medicines stay one text field, one line per medicine, with ` | ` between name, dose, place, frequency and duration. Older free text still shows. The pharmacy module keeps its own coded prescriptions.
5. Follow-ups due are calculated from the consultation, not stored. Only "will not be booked" is stored, with the reason.
6. `org.tenant.shared_clinical_history` lets clinical staff read the records of a patient their own branch has seen or booked, from every branch. It gives no right to write, nothing to reception, and nothing about patients the branch does not know. On for Vijaya, off for other organisations.

**Consequences.** No allergy or interaction check on medicines. A receptionist who may print sees the patient's medicines. Reading across branches appears in the audit list as `otherBranch`.
