-- =====================================================================
-- MC rules test items (WI-0020). LOCAL TEST DATABASE ONLY (gcasys_dbf).
--
-- Why: the PO item search filters Inventory by the PO's industry and
-- category, and the test Inventory has only General items (09 / 0000007).
-- With industry 01 + category 0000001 (the menu rows that exist for 01,
-- see industry-code-fix.sql) the search finds nothing, so no PO line can
-- be added and the Motorcycle rules cannot be tried in cas-app.
--
-- What: tag three ACTIVE General items that are on no PO and in no branch
-- stock (checked 2026-12-08) as industry 01 / category 0000001. A backup
-- table keeps their old values; the undo at the bottom puts them back.
-- Run the undo when the test is done.
-- =====================================================================

DROP TABLE IF EXISTS zz_wi0020_bak_inventory;
CREATE TABLE zz_wi0020_bak_inventory AS
SELECT sStockIDx, sIndstCdx, sCategCd1, sModified, dModified
FROM Inventory
WHERE sStockIDx IN ('GCC326000040', 'GCC326000050', 'GCC326000063')
  AND sIndstCdx = '09' AND sCategCd1 = '0000007';

UPDATE Inventory i
JOIN zz_wi0020_bak_inventory k ON k.sStockIDx = i.sStockIDx
SET i.sIndstCdx = '01', i.sCategCd1 = '0000001';

SELECT sStockIDx, sBarCodex, sDescript, sIndstCdx, sCategCd1
FROM Inventory WHERE sStockIDx IN (SELECT sStockIDx FROM zz_wi0020_bak_inventory);

-- ---------------------------------------------------------------------
-- Undo (after the test)
-- ---------------------------------------------------------------------
-- UPDATE Inventory i JOIN zz_wi0020_bak_inventory k ON k.sStockIDx = i.sStockIDx
--    SET i.sIndstCdx = k.sIndstCdx, i.sCategCd1 = k.sCategCd1;
-- DROP TABLE zz_wi0020_bak_inventory;
-- Any test PO made with these items stays (no hard deletes); void it in cas-app.
