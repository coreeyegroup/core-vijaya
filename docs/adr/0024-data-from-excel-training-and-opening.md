# ADR-0024: Data from Excel, training and opening a branch

- Status: Accepted
- Date: 2027-01-02

**Context.** The clinic starts with an empty price list, new staff, and years of old patients in a register or another program. Nobody has told us which program. Staff are new to computers, and two branches open one after the other.

**Decision.**
1. **The browser reads the Excel file, the server judges the rows.** No Excel program code runs on the server. Files go in parts of 500 lines. Headings are matched by name and can be corrected on the screen, so the clinic's own file works without rewriting.
2. **Check first, with the same code that saves.** A wrong line never stops the others. The same file again adds nothing twice.
3. **Every file can be taken back.** Used or changed records stay and are named. Nothing that has a visit or a bill is ever removed.
4. **The old file number is a field of the patient**, unique per branch, and search finds it.
5. **Import writes only through the normal services**, so price rules, access levels and logins are the same as on the screens. The person who imports staff cannot give more than they could by hand.
6. **Training and checklists are text in one file** (`backend/src/main/resources/setup/checklists.json`); the database only holds the ticks. A new point needs no database change.
7. **Ticks inform, they never lock anything.** An untrained person can sign in, and a branch can open with open points (owner's rule: do not block).

**Limits.** Old visits, bills and pictures are not imported: only the identity of a patient. Old `.xls` files must be saved as `.xlsx`. There is one audit entry per file, not per patient; the patient shows who registered them.
