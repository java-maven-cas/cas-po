-- =====================================================================
-- WI-0020 TEST DATA: Spare Parts, Purchase Order (MC 01 and Car 02 / 05 / 06)
-- Type: DUMMY DATA. TEST / STAGING DATABASES ONLY. NEVER PRODUCTION.
-- Needs: deploy/WI-0020-08-car-spareparts-menu.sql (Car SP menu) and the
--        Vehicle test data (brands ZZVH001..003).
-- Status: NOT RUN. Run only on the owner's request.
--
-- The test DB has no items in MC SPAREPARTS 0000004 or CAR SPAREPARTS
-- 0000006 (read 2026-12-11). This adds, not serialized, measure "piece/s"
-- (M0W1001), no model or colour (spare parts are picked by barcode):
--   MC  (01, 0000004): ZZSP26000001..002, brand HONDA (M0W1001)
--   Car (02, 0000006): ZZSP26000003, brand TEST HONDA CARS (ZZVH001)
--   Car (05, 0000006): ZZSP26000004, brand TEST NISSAN (ZZVH002)
--   Car (06, 0000006): ZZSP26000005, brand TEST AUTO ANY (ZZVH003)
-- and links each to an existing active supplier: Honda Prestige Mc Parts
-- Center (M02712000759) for 01, Honda Cars, Pangasinan Inc (M0W205000002)
-- for 02 and 06, Nissan Pangasinan (C00710001074) for 05. Prices are
-- made-up test values.
--
-- Not added on purpose: Inv_Master and ledger rows; PO Receiving creates
-- them. All rows carry sModified = 'WI0020-SPTEST'.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 0. Checks (read only): every reference must exist; IDs must be free
-- ---------------------------------------------------------------------
SELECT 'measure piece/s' AS sCheck, COUNT(*) AS nFound FROM Measure WHERE sMeasurID = 'M0W1001' AND cRecdStat = '1'
UNION ALL SELECT 'categories MC / CAR SPAREPARTS', COUNT(*) FROM Category WHERE sCategrCd IN ('0000004', '0000006') AND cRecdStat = '1'
UNION ALL SELECT 'brands HONDA (01) + ZZVH001..003', COUNT(*) FROM Brand
          WHERE (sBrandIDx = 'M0W1001' AND sIndstCdx = '01') OR (sBrandIDx IN ('ZZVH001', 'ZZVH002', 'ZZVH003'))
UNION ALL SELECT 'suppliers', COUNT(*) FROM AP_Client_Master WHERE sClientID IN ('M02712000759', 'M0W205000002', 'C00710001074') AND cRecdStat = '1'
UNION ALL SELECT 'test item IDs used (expect 0)', COUNT(*) FROM Inventory WHERE sStockIDx LIKE 'ZZSP%' OR sBarCodex LIKE 'ZZSP-TEST-%';
-- expected: 1, 2, 4, 3, 0

-- ---------------------------------------------------------------------
-- 1. The items
-- ---------------------------------------------------------------------
INSERT INTO Inventory
    (sStockIDx, sBarCodex, sDescript, sBriefDsc, sCategCd1, sBrandIDx, sModelIDx, sColorIDx,
     sMeasurID, sInvTypCd, sIndstCdx, nUnitPrce, nSelPrice, nDiscLev1, nDiscLev2, nDiscLev3,
     nDealrDsc, nMinLevel, nMaxLevel, cComboInv, cWthPromo, cSerialze, cUnitType, cInvStatx,
     nShlfLife, cRecdStat, sModified, dModified)
SELECT * FROM (
    SELECT 'ZZSP26000001' AS sStockIDx, 'ZZSP-TEST-0001' AS sBarCodex, 'TEST MC OIL FILTER' AS sDescript, 'TEST OIL FILTER' AS sBriefDsc,
           '0000004' AS sCategCd1, 'M0W1001' AS sBrandIDx, NULL AS sModelIDx, NULL AS sColorIDx,
           'M0W1001' AS sMeasurID, '0002' AS sInvTypCd, '01' AS sIndstCdx, 185.0000 AS nUnitPrce, 0.00 AS nSelPrice,
           0.00 AS nDiscLev1, 0.00 AS nDiscLev2, 0.00 AS nDiscLev3, 0.00 AS nDealrDsc, 0 AS nMinLevel, 0 AS nMaxLevel,
           '0' AS cComboInv, '0' AS cWthPromo, '0' AS cSerialze, '0' AS cUnitType, '1' AS cInvStatx,
           0 AS nShlfLife, '1' AS cRecdStat, 'WI0020-SPTEST' AS sModified, NOW() AS dModified
    UNION ALL SELECT 'ZZSP26000002', 'ZZSP-TEST-0002', 'TEST MC BRAKE SHOE SET', 'TEST BRAKE SHOE',
           '0000004', 'M0W1001', NULL, NULL, 'M0W1001', '0002', '01', 420.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '0', '0', '1', 0, '1', 'WI0020-SPTEST', NOW()
    UNION ALL SELECT 'ZZSP26000003', 'ZZSP-TEST-0003', 'TEST CAR AIR FILTER HONDA', 'TEST AIR FILTER H',
           '0000006', 'ZZVH001', NULL, NULL, 'M0W1001', '0002', '02', 1250.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '0', '0', '1', 0, '1', 'WI0020-SPTEST', NOW()
    UNION ALL SELECT 'ZZSP26000004', 'ZZSP-TEST-0004', 'TEST CAR BRAKE PAD NISSAN', 'TEST BRAKE PAD N',
           '0000006', 'ZZVH002', NULL, NULL, 'M0W1001', '0002', '05', 2350.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '0', '0', '1', 0, '1', 'WI0020-SPTEST', NOW()
    UNION ALL SELECT 'ZZSP26000005', 'ZZSP-TEST-0005', 'TEST CAR WIPER BLADE', 'TEST WIPER',
           '0000006', 'ZZVH003', NULL, NULL, 'M0W1001', '0002', '06', 680.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '0', '0', '1', 0, '1', 'WI0020-SPTEST', NOW()
) t
WHERE NOT EXISTS (SELECT 1 FROM Inventory i  -- CONVERT: the table is latin1, the literals follow the client
                  WHERE i.sStockIDx = CONVERT(t.sStockIDx USING latin1)
                    AND i.sIndstCdx = CONVERT(t.sIndstCdx USING latin1));

-- ---------------------------------------------------------------------
-- 2. Supplier links (so Enter / F3 and the suggestions find them)
-- ---------------------------------------------------------------------
INSERT INTO inv_supplier (sStockIDx, sIndstCdx, sSupplier, nUnitPrce, nAvePurcx, sSourceNo, cRecdStat)
SELECT i.sStockIDx, i.sIndstCdx,
       CASE i.sIndstCdx WHEN '01' THEN 'M02712000759' WHEN '05' THEN 'C00710001074' ELSE 'M0W205000002' END,
       i.nUnitPrce, i.nUnitPrce, NULL, '1'
FROM Inventory i
WHERE i.sStockIDx LIKE 'ZZSP26%'
  AND i.sModified = 'WI0020-SPTEST'
  AND NOT EXISTS (SELECT 1 FROM inv_supplier s
                  WHERE s.sStockIDx = i.sStockIDx AND s.sIndstCdx = i.sIndstCdx);

-- ---------------------------------------------------------------------
-- 3. Check: 5 items, each with its brand and supplier
-- ---------------------------------------------------------------------
SELECT i.sIndstCdx, i.sCategCd1, i.sStockIDx, i.sBarCodex, i.sDescript, b.sDescript AS sBrand,
       i.nUnitPrce, i.cSerialze, s.sSupplier
FROM Inventory i
LEFT JOIN Brand b ON b.sBrandIDx = i.sBrandIDx AND b.sIndstCdx = i.sIndstCdx
LEFT JOIN inv_supplier s ON s.sStockIDx = i.sStockIDx AND s.sIndstCdx = i.sIndstCdx
WHERE i.sModified = 'WI0020-SPTEST'
ORDER BY i.sStockIDx;

-- ---------------------------------------------------------------------
-- Undo
-- Before anything is received: the DELETEs remove the test data.
-- After a receiving is confirmed: do NOT delete; deactivate only.
-- ---------------------------------------------------------------------
-- (not received yet)
-- DELETE FROM inv_supplier WHERE sStockIDx LIKE 'ZZSP26%';
-- DELETE FROM Inventory    WHERE sModified = 'WI0020-SPTEST' AND sStockIDx LIKE 'ZZSP26%';
-- (already received)
-- UPDATE inv_supplier SET cRecdStat = '0' WHERE sStockIDx LIKE 'ZZSP26%';
-- UPDATE Inventory    SET cRecdStat = '0' WHERE sModified = 'WI0020-SPTEST' AND sStockIDx LIKE 'ZZSP26%';
