# Phase 7: data and training

Status: built; the owner checks everything together after Phase 8. Date: 2027-01-02. Reasons: ADR-0024.

| Need | Where |
|---|---|
| Price list, staff and old patients from Excel | menu **Data from Excel** |
| Take a wrong file back | the same page, **Earlier files**, Take back |
| Find an old patient | search by the old file number |
| One-page guide for each job, to print | menu **Training** |
| Practise with test patients and tick the tasks | Training, with your own login |
| See and confirm who is ready | Training, **Who is ready** (manager, administrator) |

## Who may do what

| List | Who |
|---|---|
| Prices | developer, administrator |
| Staff | the same people who may add staff; a manager cannot add a doctor |
| Old patients | developer, administrator |

## Check later

1. Download the price template, fill three lines, one without a price. The check names the wrong line.
2. Bring in the same file twice: the second time nothing is new.
3. Take the file back.
4. Bring in two old patients and find one by the old number.
5. Sign in as reception, open Training, tick one task; then confirm the person as manager.
