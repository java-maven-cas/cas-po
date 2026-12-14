-- =====================================================================
-- WI-0020 TEST DATA: Food, Purchase Order (LP 04 / 0000008, Monarch Food 03 / 0000009)
-- Type: DUMMY DATA. TEST / STAGING DATABASES ONLY. NEVER PRODUCTION.
-- Needs: deploy/WI-0020-09-food-menu.sql (food menus, PUR for 04).
-- Status: NOT RUN. Run only on the owner's request.
--
-- The test DB has no food items and no food supplier (read 2026-12-12).
-- Owner 2026-12-12: "Any existing supplier". Uses Home Ideas, Superstore
-- (M00110011860), the most-used active supplier on General POs; it is
-- NOT a real food supplier, only a test link.
-- Adds, not serialized, no brand / model / colour (picked by barcode):
--   LP - Food (04, 0000008):      ZZFD26000001 (kilo/s), ZZFD26000002 (pack/s)
--   Monarch - Food (03, 0000009): ZZFD26000003 (kilo/s), ZZFD26000004 (pack/s)
-- Quantities are whole numbers (owner 2026-12-12). Prices are made-up.
-- Not added on purpose: Inv_Master and ledger rows; PO Receiving creates
-- them. All rows carry sModified = 'WI0020-FDTEST'.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 0. Checks (read only): every reference must exist; IDs must be free
-- ---------------------------------------------------------------------
SELECT 'measures kilo/s, pack/s' AS sCheck, COUNT(*) AS nFound FROM Measure WHERE sMeasurID IN ('GCC3056', 'GCC6001') AND cRecdStat = '1'
UNION ALL SELECT 'categories LP / Monarch Food', COUNT(*) FROM Category WHERE sCategrCd IN ('0000008', '0000009') AND cRecdStat = '1'
UNION ALL SELECT 'supplier Home Ideas', COUNT(*) FROM AP_Client_Master WHERE sClientID = 'M00110011860' AND cRecdStat = '1'
UNION ALL SELECT 'test item IDs used (expect 0)', COUNT(*) FROM Inventory WHERE sStockIDx LIKE 'ZZFD%' OR sBarCodex LIKE 'ZZFD-TEST-%';
-- expected: 2, 2, 1, 0

-- ---------------------------------------------------------------------
-- 1. The items
-- ---------------------------------------------------------------------
INSERT INTO Inventory
    (sStockIDx, sBarCodex, sDescript, sBriefDsc, sCategCd1, sBrandIDx, sModelIDx, sColorIDx,
     sMeasurID, sInvTypCd, sIndstCdx, nUnitPrce, nSelPrice, nDiscLev1, nDiscLev2, nDiscLev3,
     nDealrDsc, nMinLevel, nMaxLevel, cComboInv, cWthPromo, cSerialze, cUnitType, cInvStatx,
     nShlfLife, cRecdStat, sModified, dModified)
SELECT * FROM (
    SELECT 'ZZFD26000001' AS sStockIDx, 'ZZFD-TEST-0001' AS sBarCodex, 'TEST LP CHICKEN WINGS' AS sDescript, 'TEST WINGS' AS sBriefDsc,
           '0000008' AS sCategCd1, NULL AS sBrandIDx, NULL AS sModelIDx, NULL AS sColorIDx,
           'GCC3056' AS sMeasurID, '0002' AS sInvTypCd, '04' AS sIndstCdx, 260.0000 AS nUnitPrce, 0.00 AS nSelPrice,
           0.00 AS nDiscLev1, 0.00 AS nDiscLev2, 0.00 AS nDiscLev3, 0.00 AS nDealrDsc, 0 AS nMinLevel, 0 AS nMaxLevel,
           '0' AS cComboInv, '0' AS cWthPromo, '0' AS cSerialze, '0' AS cUnitType, '1' AS cInvStatx,
           0 AS nShlfLife, '1' AS cRecdStat, 'WI0020-FDTEST' AS sModified, NOW() AS dModified
    UNION ALL SELECT 'ZZFD26000002', 'ZZFD-TEST-0002', 'TEST LP BURGER BUNS 12S', 'TEST BUNS',
           '0000008', NULL, NULL, NULL, 'GCC6001', '0002', '04', 95.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '0', '0', '1', 0, '1', 'WI0020-FDTEST', NOW()
    UNION ALL SELECT 'ZZFD26000003', 'ZZFD-TEST-0003', 'TEST MONARCH PORK BELLY', 'TEST PORK BELLY',
           '0000009', NULL, NULL, NULL, 'GCC3056', '0002', '03', 340.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '0', '0', '1', 0, '1', 'WI0020-FDTEST', NOW()
    UNION ALL SELECT 'ZZFD26000004', 'ZZFD-TEST-0004', 'TEST MONARCH COFFEE BEANS 1KG', 'TEST COFFEE',
           '0000009', NULL, NULL, NULL, 'GCC6001', '0002', '03', 780.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '0', '0', '1', 0, '1', 'WI0020-FDTEST', NOW()
) t
WHERE NOT EXISTS (SELECT 1 FROM Inventory i  -- CONVERT: the table is latin1, the literals follow the client
                  WHERE i.sStockIDx = CONVERT(t.sStockIDx USING latin1)
                    AND i.sIndstCdx = CONVERT(t.sIndstCdx USING latin1));

-- ---------------------------------------------------------------------
-- 2. Supplier links (so Enter / F3 and the suggestions find them)
-- ---------------------------------------------------------------------
INSERT INTO inv_supplier (sStockIDx, sIndstCdx, sSupplier, nUnitPrce, nAvePurcx, sSourceNo, cRecdStat)
SELECT i.sStockIDx, i.sIndstCdx, 'M00110011860', i.nUnitPrce, i.nUnitPrce, NULL, '1'
FROM Inventory i
WHERE i.sStockIDx LIKE 'ZZFD26%'
  AND i.sModified = 'WI0020-FDTEST'
  AND NOT EXISTS (SELECT 1 FROM inv_supplier s
                  WHERE s.sStockIDx = i.sStockIDx AND s.sIndstCdx = i.sIndstCdx);

-- ---------------------------------------------------------------------
-- 3. Check: 4 items, each with its measure and supplier
-- ---------------------------------------------------------------------
SELECT i.sIndstCdx, i.sCategCd1, i.sStockIDx, i.sBarCodex, i.sDescript, m.sDescript AS sMeasure,
       i.nUnitPrce, s.sSupplier
FROM Inventory i
LEFT JOIN Measure m ON m.sMeasurID = i.sMeasurID
LEFT JOIN inv_supplier s ON s.sStockIDx = i.sStockIDx AND s.sIndstCdx = i.sIndstCdx
WHERE i.sModified = 'WI0020-FDTEST'
ORDER BY i.sStockIDx;

-- ---------------------------------------------------------------------
-- Undo
-- Before anything is received: the DELETEs remove the test data.
-- After a receiving is confirmed: do NOT delete; deactivate only.
-- ---------------------------------------------------------------------
-- (not received yet)
-- DELETE FROM inv_supplier WHERE sStockIDx LIKE 'ZZFD26%';
-- DELETE FROM Inventory    WHERE sModified = 'WI0020-FDTEST' AND sStockIDx LIKE 'ZZFD26%';
-- (already received)
-- UPDATE inv_supplier SET cRecdStat = '0' WHERE sStockIDx LIKE 'ZZFD26%';
-- UPDATE Inventory    SET cRecdStat = '0' WHERE sModified = 'WI0020-FDTEST' AND sStockIDx LIKE 'ZZFD26%';
