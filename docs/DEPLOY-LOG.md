# WI-0020 SQL log (cas-po, industry Purchase Orders)

Every SQL statement WI-0020 needs or has run, in the order to run it. Paths are relative to this `docs/` folder. Each file checks before and after, skips what already exists, and has its undo at the bottom.

## Run when deploying

| Order | File | Type | Where it may run | Local test DB `gcasys_dbf` |
|---|---|---|---|---|
| 1 | `deploy/WI-0020-01-mc-menu.sql` | Configuration: Motorcycle menu rows under industry 01 (copies of the 02 rows for MC UNIT 0000003 and MC SPAREPARTS 0000004; MC Receiving > New corrected to `DeliveryAcceptance_EntryMCController`) | Test, staging; production only with the data owner's approval | Run 2026-12-08: 30 + 30 rows added |
| 2 | `deploy/WI-0020-02-user-manager-mc-menu.sql` | Configuration: Parameter > User Manager (menu 2500000051) under Motorcycle 01 / 0000003 and 01 / 0000004 (copies of its 01 / '0' row, same user rights). Undo: rows with sModified 'WI0020-02' | Test, staging; production only with the data owner's approval | Run 2026-12-08: 2 rows added |
| 3 | `deploy/WI-0020-03-po-menu-rights.sql` | **Access control**: Purchasing > Order menu items by user level (New 1 encoder, Confirm 2 supervisor, Approve 16 department manager, History 19), in xxxSysMenu and every xxxSysMenuOthers row. Branch / area managers (4 / 8) no longer see them. Undo: back to 1 | Test, staging; production only with the data owner's approval | Run 2026-12-08: 28 rows set |
| 4 | `deploy/WI-0020-04-mp-menu.sql` | Configuration: Mobile Phone menu rows under industry 00 (copies of the 31 rows under the old code 01 / CELLPHONE 0000001; PO rights as step 03). Undo: rows with sModified 'WI0020-04' | Test, staging; production only with the data owner's approval | Run 2026-12-11 (owner: "Yes, run on test DB"): 31 rows added; PO items New 1, Confirm 2, Approve 16, History 19 |
| 5 | `deploy/WI-0020-05-po-detail-addlinfo.sql` | **Schema**: adds PO_Detail.sAddlInfo varchar(256) NULL after sDescript (bundle / promo information, PO-BR-030). Then every workstation: `deploy/metadata/Model_PO_Detail.xml` (database first, then the file). Owner 2026-12-11: "DB is approved" | Test, staging, production (record the approver first) | Run 2026-12-11 (owner: "Yes, run on test DB"): column added at position 5 after sDescript. This workstation's metadata replaced (old file kept as `Model_PO_Detail.xml.before-WI0020-05`) |
| 6 | `deploy/WI-0020-06-vehicle-menu.sql` | Configuration: Vehicle Purchasing > Order items (New, Confirm, Approve, History) under CAR UNIT 0000005 for Auto Group 02, 05 and 06 (12 rows, copied from the MC rows with MC changed to Car; levels as step 03). Undo: rows with sModified 'WI0020-06' | Test, staging; production only with the data owner's and release authority's approval (**not** part of APR-0012) | Run 2026-12-11 (owner: "Yes, run them"): 12 rows; New 1, Confirm 2, Approve 16, History 19 |
| 7 | `deploy/WI-0020-07-industry-modules.sql` | Configuration: switches on the menu modules in xxxSysModulesIndustry: 00 Mobile Phone PUR + INV, 05 Auto Group - Nissan PUR. Without it cas-app shows no menus for 00 or 05. Undo: rows with sModified 'WI0020-07' | Test, staging; production only with the data owner's and release authority's approval (not part of APR-0012) | Run 2026-12-11 (owner: "Yes, run step 07"): 3 rows; cas-app menu query now gives MP (00 / 0000001) 30 items, Nissan (05 / 0000005) 4, all with the 4 PO items |
| 8 | `deploy/WI-0020-08-car-spareparts-menu.sql` | Configuration: Car Spare Parts PO menu (New, Confirm, Approve, History) under CAR SPAREPARTS 0000006 for 02 / 05 / 06, copied from MC Spare Parts (01 / 0000004) with SPMC changed to SPCar. Needs steps 03 and 07. Undo: rows with sModified 'WI0020-08' | Test, staging; production only with the data owner's and release authority's approval (not part of APR-0012) | Run 2026-12-11 (owner: "Yes, run them"): 12 rows; New 1, Confirm 2, Approve 16, History 19 |
| 9 | `deploy/WI-0020-09-food-menu.sql` | Configuration: Food PO menu (New, Confirm, Approve, History) for LP - Food 0000008 under 04 Pedritos Group and Monarch - Food 0000009 under 03 Hospitality (owner 2026-12-12), copied from MC with MC changed to LP / MonarchFood: 8 rows; plus PUR module for 04. Needs step 03. Undo: rows with sModified 'WI0020-09' | Test, staging; production only with the data owner's and release authority's approval (not part of APR-0012) | Run 2026-12-12 (owner: "Yes, run step 09"): first try stopped at the menu insert (ERROR 1270 collation, nothing written); fixed with CONVERT(... USING latin1) and re-run: 8 menu rows + PUR for 04; cas-app menu query: LP (04 / 0000008) 4 items, Monarch Food (03 / 0000009) 4 |
| 10 | `deploy/WI-0020-10-appliances-industry.sql` | Master data + configuration: new Industry 11 Appliances (owner 2026-12-12), PUR + INV modules for 11, PO menu (New, Confirm, Approve, History) under APPLIANCES 0000002 copied from MC with MC changed to Appliances. Needs step 03. Undo before use: rows with sModified 'WI0020-10'; after use: deactivate | Test, staging; production only with the data owner's and release authority's approval (not part of APR-0012) | Run 2026-12-12 (owner: "create industry code for appliance and use 0000002 category"): checks 0/0/0/4/1; industry 11, 2 modules, 4 menu rows; cas-app menu query 4 PO items |

## Production approval

- **APR-0012 (2026-12-11):** approval given in chat for production steps 01-05 as written ("Approve all five"), including step 03 as is (branch and area managers lose the four Purchasing > Order items). Approvals so far:
  - 1st: **Michael Cuison, Lead Developer**, 2026-12-11, all five steps (technical approval).
  - Still needed: **data owner** (finance head, Rex Adversalo) and **release authority** (company management, not yet named).
- Project profile section 5: production changes to configuration and schema belong to the **data owner** (finance head, Rex Adversalo), and deployment to the **release authority** (company management, not yet named). Until the approver is confirmed as one of those, or they also approve, production stays **NOT CLEARED**.
- Before running each step on production: take a backup; run the file's "Before" query and stop if the counts differ from the test DB (01: 0/0, 02: 1 source row, 03: all 1, 04: 0 under 00, 05: column missing); compare `deploy/metadata/Model_PO_Detail.xml` with production's PO_Detail before copying it to workstations; run step 05 after hours. Record date, who ran it and the After results here.

## Test environments only (never production)

| Order | File | Type | Local test DB `gcasys_dbf` |
|---|---|---|---|
| T1 | `test-data/WI-0020-mc-units-test-data.sql` | Dummy data: 3 serialized HONDA unit items (ZZMC26000001-003, industry 01, category 0000003) linked to supplier HONDA Phils. Inc. (M00105000001). Needs step 1 | Run 2026-12-08: 3 items, 3 supplier links |
| T2 | `test-data/WI-0020-mp-units-test-data.sql` | Dummy data: 3 serialized Samsung phones (ZZMP26000001-003, industry 00, category 0000001) linked to supplier Samsung Electronics Phils. Corp. (C00000001005). Needs step 4 | Run 2026-12-11: 3 items, 3 supplier links |
| T3 | `test-data/WI-0020-vehicle-test-data.sql` | Dummy data: 3 TEST brands and models (one per 02 / 05 / 06) and 3 serialized car items ZZVH26000001-003 (CAR UNIT 0000005), linked to Honda Cars, Pangasinan Inc (02, 06) and Nissan Pangasinan (05). Needs step 6 | Run 2026-12-11: 3 brands, 3 models, 3 items, 3 supplier links |
| T4 | `test-data/WI-0020-spareparts-test-data.sql` | Dummy spare parts: 2 MC (01 / 0000004, HONDA, Honda Prestige Mc Parts Center) and 3 Car (0000006: 02, 05, 06 with the test car brands and suppliers), ZZSP-TEST-0001..0005. Needs step 8 and T3 | Run 2026-12-11: 5 items, 5 supplier links; checks 1/2/4/3/0 |
| T5 | `test-data/WI-0020-food-test-data.sql` | Dummy food: 2 LP (04 / 0000008) and 2 Monarch Food (03 / 0000009) items, ZZFD-TEST-0001..0004, kilo/s and pack/s, all linked to Home Ideas, Superstore (M00110011860; owner: "Any existing supplier", not a real food supplier). Needs step 9 | Run 2026-12-12: checks 2/2/1/0; 4 items, 4 supplier links |
| T6 | `test-data/WI-0020-appliances-test-data.sql` | Dummy appliances (industry 11, 0000002): brands ZZAP001 TEST LG, ZZAP002 TEST CARRIER; 3 serialized items ZZAP-TEST-0001..0003 on measure piece/s; suppliers LG Electronics Philippines, Inc. and Concepcion Durables, Inc. Needs step 10 | Run 2026-12-12 (owner: "Yes, add them"): checks 1/3/1/1/2/0/0/0; 2 brands, 3 models, 3 items, 3 supplier links |
| - | `mc-test-items.sql` | Dummy data for the earlier 01/0000001 workaround (3 General items retagged) | Run 2026-12-08. No longer needed: run its undo |

## Do not run

| File | Why |
|---|---|
| `industry-code-fix.sql` | Too narrow: all configuration tables use the old industry numbering. Kept as a record of the findings; the full renumbering needs the data owner's mapping |

## Settings outside SQL

- `sys.CAS.Category` in GhostRiderCAS.properties decides which category's menus cas-app shows (read once at start-up). For Motorcycle units: `0000003`; MC spare parts: `0000004`. Restart cas-app after changing it, then F12 -> Motorcycle.
- Mobile Phone: `sys.CAS.Category` = `0000001` (CELLPHONE), restart cas-app, then F12 -> Mobile Phone.
- Vehicle: `sys.CAS.Category` = `0000005` (CAR UNIT), restart cas-app, then F12 -> Auto Group - Honda Cars, Nissan or Any.
- After step 5, every workstation: `config/metadata/new/Model_PO_Detail.xml` from `deploy/metadata/` (adds sAddlInfo). Until then the MP screens hide the Bundle / Promo field and column; nothing else changes.
- Every workstation: `config/metadata/new/Model_xxxSysUser.xml` must be complete (User Manager fails to open with an NPE otherwise). A known-good copy for `xxxSysUser` as on the test DB is in `deploy/metadata/`; compare before copying (the table may differ per database).

Spare Parts setting: MC Spare Parts uses `sys.CAS.Category`=`0000004` (F12 Motorcycle); Car Spare Parts uses `0000006` (F12 Auto Group - Honda Cars / Nissan / Any).

Food setting: LP uses `sys.CAS.Category`=`0000008` (F12 Pedritos Group); Monarch Food uses `0000009` (F12 Hospitality).

Appliances setting: `sys.CAS.Category`=`0000002` (F12 Appliances). Industry 11 uses the General PO rules until the Appliance rules are decided.

Finding 2026-12-12: measure UNITS (M0W2028) is inactive (cRecdStat 0) on the test DB, but the T3 Vehicle test cars use it; their check counted it without the status. Appliances (T6) use the active piece/s (M0W1001). Fixed 2026-12-12 (owner: "Yes, move them"): the 3 T3 cars updated to M0W1001 on the test DB (3 rows; all now on an active measure), and the T3 script now uses M0W1001 and checks it is active.

## WI-0024 (PO Cancellation)

| Order | File | Type | Where it may run | Local test DB `gcasys_dbf` |
|---|---|---|---|---|
| 1 | `deploy/WI-0024-01-report-menu.sql` | Configuration: Others > Reports > PO Cancellation (menu 2500000303), placed under the same 17 industry / category pairs as the request report (2500000210). Needs cas-poqt WI-0022-06. Undo: rows with sModified 'WI0024-01' | Test, staging; production only with the data owner's and release authority's approval | Run 2026-12-22 (owner: "Yes, run it"): checks 0 / 0 / 17; 1 menu row + 17 placement rows; rights and commands equal to the request report rows (nUserRght NULL on all, as on 2500000210 and 2500000302) |
| 2 | `deploy/WI-0024-02-cancel-menus.sql` | Configuration: Purchasing > Order Cancel (New 2500000034, Confirmation 2500000035, History 2500000036) for the PO industries that had none: Car 02/05/06 0000005, Car spare parts 02/05/06 0000006, Monarch Food 03 0000009, LP Food 04 0000008, Appliances 11 0000002 (27 rows, copied from Motorcycle 01/0000003; industry 08 left out, no PUR). Needs WI-0020-06, -08, -09, -10. Undo: rows with sModified 'WI0024-02' | Test, staging; production only with the data owner's and release authority's approval | Run 2026-12-23 (owner: "Yes, run both"): checks 0 / 3; 27 rows, each to the cas-po screen key |

### WI-0024 test environments only (never production)

| Order | File | Type | Local test DB `gcasys_dbf` |
|---|---|---|---|
| T1 | `test-data/WI-0024-01-repair-po-cancelled.sql` | Data repair: PO_Detail.nCancelld on 4 lines of 2 POs (GCC326001308 line 1, M0W126000273 lines 1-3) left negative by the old Void (F2), set to the sum of their confirmed cancellations. GK0126000061 line 2 is left (owner 2026-12-23: "Leave it as is"). Guarded updates; undo in the file | Run 2026-12-23 (owner: "Yes, run both"): before -3, -1, -1, -15; after 0, 1, 1, 15; 0 negative lines left; only GK0126000061 line 2 still differs (left on purpose) |
