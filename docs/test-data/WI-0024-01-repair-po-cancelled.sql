-- WI-0024 test T1: repair PO_Detail.nCancelld on the test DB (rules file section 9, O3)
-- Request : owner (Michael Cuison, Lead Developer), 2026-12-23, in chat ("yes" to
--           "Start slice 5": write the repair script; run it only on the owner's go-ahead).
-- Purpose : PO lines whose cancelled quantity the old PO Cancellation code left wrong
--           (defect F2: Void set nCancelld to minus the quantity). Each line is set to
--           the sum of its confirmed cancellations (status 1), as POCancellationBalance
--           now keeps it.
-- Rows    : found on the test DB 2026-12-23 (read only), 5 lines on 3 POs differ.
--           Repaired here (4 lines, 2 POs):
--             GCC326001308 line 1  GMO125000168  -3.00 -> 0.00   (only cancellation GCC326000161 is Void)
--             M0W126000273 line 1  M0W126000089  -1.00 -> 1.00   (confirmed GCC326000088; Void GCC326000087)
--             M0W126000273 line 2  M0W126000090  -1.00 -> 1.00
--             M0W126000273 line 3  M0W126000091 -15.00 -> 15.00
--           NOT repaired (owner 2026-12-23: "Leave it as is"):
--             GK0126000061 line 2  GK0126000048   2.00, recomputed 0.00. The confirmed
--             cancellation GK0126000001 cancels item GK0126000050, which is not on this
--             PO (the old wrong-line defect F8); the 2.00 is probably the real cancellation.
--           PO M0W126000273 stays Cancelled (3): after the repair every line is fully
--           cancelled and nothing was received (decision 4).
-- Where   : TEST environments only. Never production: production was not checked and
--           may hold different rows (rules file section 9).
-- Status  : RUN on the test DB (gcasys_dbf) 2026-12-23 (owner: "Yes, run both"): 4 lines set;
--           after: 0 negative lines, only GK0126000061 line 2 differs (left on purpose).
-- Safe to re-run: each UPDATE changes the line only while it still holds the bad value.

-- Check before running (expect 4 rows, nCancelld -3, -1, -1, -15):
-- SELECT sTransNox, nEntryNox, sStockIDx, nQuantity, nReceived, nCancelld FROM PO_Detail
--  WHERE (sTransNox = 'GCC326001308' AND nEntryNox = 1) OR (sTransNox = 'M0W126000273' AND nEntryNox IN (1, 2, 3))
--  ORDER BY sTransNox, nEntryNox;

UPDATE PO_Detail SET nCancelld = 0.00, dModified = NOW()
 WHERE sTransNox = 'GCC326001308' AND nEntryNox = 1 AND sStockIDx = 'GMO125000168' AND nCancelld = -3.00;
UPDATE PO_Detail SET nCancelld = 1.00, dModified = NOW()
 WHERE sTransNox = 'M0W126000273' AND nEntryNox = 1 AND sStockIDx = 'M0W126000089' AND nCancelld = -1.00;
UPDATE PO_Detail SET nCancelld = 1.00, dModified = NOW()
 WHERE sTransNox = 'M0W126000273' AND nEntryNox = 2 AND sStockIDx = 'M0W126000090' AND nCancelld = -1.00;
UPDATE PO_Detail SET nCancelld = 15.00, dModified = NOW()
 WHERE sTransNox = 'M0W126000273' AND nEntryNox = 3 AND sStockIDx = 'M0W126000091' AND nCancelld = -15.00;

-- Check after running (expect 0 negative lines, and only GK0126000061 line 2 left
-- differing from its confirmed cancellations):
-- SELECT COUNT(*) FROM PO_Detail WHERE nCancelld < 0;
-- SELECT d.sTransNox, d.nEntryNox, d.nCancelld FROM PO_Detail d
--  WHERE ABS(d.nCancelld - (SELECT IFNULL(SUM(cd.nQuantity), 0) FROM PO_Cancellation_Detail cd
--        JOIN PO_Cancellation_Master cm ON cm.sTransNox = cd.sTransNox AND cm.cTranStat = '1'
--        WHERE cd.sOrderNox = d.sTransNox AND cd.sStockIDx = d.sStockIDx)) > 0.001;

-- Backout (puts the bad values back):
-- UPDATE PO_Detail SET nCancelld = -3.00 WHERE sTransNox = 'GCC326001308' AND nEntryNox = 1;
-- UPDATE PO_Detail SET nCancelld = -1.00 WHERE sTransNox = 'M0W126000273' AND nEntryNox IN (1, 2);
-- UPDATE PO_Detail SET nCancelld = -15.00 WHERE sTransNox = 'M0W126000273' AND nEntryNox = 3;