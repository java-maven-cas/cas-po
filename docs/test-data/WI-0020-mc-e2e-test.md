# WI-0020: Motorcycle PO end-to-end test (test DB only)

The owner runs this in cas-app on the local test DB `gcasys_dbf`. Fill in the **Result** column (PASS / FAIL + what you saw).

## Before you start (checked 2026-12-10, read-only queries)

| Check | State |
|---|---|
| Test units ZZMC26000001-003 (industry 01, category 0000003, active) | Ready: CLICK125i RED, BEAT PREMIUM BLACK, CLICK 150 WHITE |
| Supplier links to HONDA Phils. Inc. (M00105000001) | Ready: 75,000 / 62,000 / 98,000 |
| Menu rights 01/0000003: PO New 1, Confirm 2, Approve 16, History 19; Receiving New/Confirmation/History 1 | Ready |
| PUR enabled for industry 01 | Ready |
| cas-app `target/lib` jars = latest builds (cas-po, cas-porc, cas-security, appdriver-base, appdriver-agent) | Ready |
| Accounts (gRider, active): encoders (level 1), supervisors (2), department managers (16), sysadmins (64) | Exist. You need **three different people**: encoder, supervisor, department manager |
| `sys.CAS.Category` in GhostRiderCAS.properties | **You set it to `0000003`** (it was `0000001` for the earlier workaround), restart cas-app, F12 -> Motorcycle |

## Steps

| # | Who | Do | Expected | Result |
|---|---|---|---|---|
| 1 | Encoder | Open the menu drawer | Purchasing > Order shows **New** and **History** only (no Confirm, no Approve) | |
| 2 | Encoder | Order > New (Ctrl+N). Supplier HONDA Phils. Inc. Brand: type HON, Enter | Brand search finds HONDA | |
| 3 | Encoder | Model: type CLICK, Enter or F3; then Variant and Color | Only HONDA units; after the model, Color lists that model's colours | |
| 3a | Encoder | On a new line, type 2+ letters in Brand, then Model, Variant, Color, and wait | A list drops down under each field (Up/Down, Enter or click picks, Esc closes); the pick fills the line as Enter / F3 does. Variant / Color list nothing until a brand is set | |
| 4 | Encoder | Order Qty 2, Enter | Row 2 opens with **no qty** (not copied) and **HONDA already in Brand** (changeable) | |
| 4a | Encoder | In the header: type a date in a date field and press Enter; type in Remarks and press Enter (Ctrl+Enter for a new line) | Enter keeps the date / text and moves to the next field | |
| 5 | Encoder | Set a qty to 1.5 and Save | Refused: whole units only | |
| 6 | Encoder | Set unit price 0 and Save | Refused: price must be above 0 | |
| 7 | Encoder | Make it a direct PO (not from a quotation/request) with Remarks empty, Save | Refused: a direct PO needs a reason in Remarks | |
| 8 | Encoder | Fix: qty 2, price 75,000, a reason in Remarks. Save | Saved; note the PO number: ____ | |
| 9 | Supervisor | Menu shows Order **Confirm** and **History** only. Confirm the PO | Confirmed | |
| 10 | Sysadmin (optional, a second PO) | A sysadmin sees every item: prepare a second PO, have it confirmed, then try to Approve it as the same sysadmin | Asked for another approving officer; the preparer can't approve (no self-approval) | |
| 11 | Department manager | Menu shows Order **Approve** and **History** only. Approve the PO | Approved (status 5) | |
| 12 | Encoder | Order > History: open the PO | Shows approved, with its lines | |
| 13 | Encoder | Receiving > New: pick the approved PO. First type the **same** engine number on both units | Refused: engine/frame numbers must be unique in industry 01 | |
| 14 | Encoder | Give each unit its own engine and frame numbers, Save | Saved; note the receiving number: ____ | |
| 15 | Encoder | Receiving > Confirmation: confirm the receiving | Confirmed; the units get Inv_Master / Inv_Serial rows | |
| 16 | Sysadmin | Administration > Menu Maintenance: add a test screen under any group, tick Encoder, Save; sign in as encoder | It shows for the encoder. Then deactivate it | |

If a step fails: send the screenshot and the console text (cas-app log), and the step number.

## After the test

- The test PO and receiving stay on the test DB (no hard deletes); they use only ZZMC test units.
- Still to undo from the earlier workaround: `mc-test-items.sql` (GCC326000040 / 050 / 063 are still 01 / 0000001). Run its undo when you no longer need category 0000001.
