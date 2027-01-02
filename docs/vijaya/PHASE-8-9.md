# Phases 8 and 9: opening the branches

Status: built; your manual tests start here. Date: 2027-01-03. Reasons: ADR-0024.

Everything is under the menu **Opening and problems**, for the branch chosen at the top.

| Tab | What it does | Who |
|---|---|---|
| Ready to open | the program checks prices, staff, registration numbers, address, GST, training; below it a list to tick | manager, administrator, developer |
| Every day | morning and evening list for the first weeks | the same |
| Problems | everybody writes what does not work; the branch answers | everybody / manager |
| Test list | 33 tests of Phases 1 to 9 to tick, with a note where something fails | the same |
| Both branches | copy settings and prices, doctors booked twice, shared staff, patients seen at both | the same; copying: administrator |

Print sizes: Centres, the branch, **Edit printing** (token roll 58 or 80 mm, A4 or A5, your own letterhead).

Nothing here blocks anything. A branch can open with open points.

## Plan for Vijayanagar

| When | What |
|---|---|
| 2 weeks before | bring in prices and staff; registration numbers; print sizes |
| 1 week before | training with test patients; test list; old patients |
| The evening before | `core-vijaya backup`, `core-vijaya test-data clear`, Ready to open is green |
| First day | fewer appointments; one person helps at reception; paper forms at the desk |
| First week | Every day list, morning and evening; problems answered the same evening |
| After 4 weeks | decide about Nagadevanahalli |

If the program cannot be used on a day: work on paper (Help centre, "When the system is down") and type it in later.

## Plan for Nagadevanahalli

1. Choose Nagadevanahalli at the top. Tab Both branches: copy the settings and prices of Vijayanagar.
2. Bring in its own staff and old patients. Old file numbers may be the same as at Vijayanagar.
3. Go through Ready to open.
4. What you learned at Vijayanagar: read its solved problems once before opening.
