-- =====================================================================
-- WI-0020 TEST DATA: Mobile Phone units, Purchase Order
-- Type: DUMMY DATA. TEST / STAGING DATABASES ONLY. NEVER PRODUCTION.
-- Needs: deploy/WI-0020-04-mp-menu.sql first (menu under 00).
-- Status: NOT RUN. Run only on the owner's request.
--
-- Adds three serialized Mobile Phone items (industry 00, category 0000001
-- CELLPHONE, brand Samsung) on existing models and colours (read on the
-- test DB 2026-12-11), and links them to the existing supplier Samsung
-- Electronics Phils. Corp. so the PO's barcode / model search (Enter / F3,
-- supplier's items only) finds them. The prices are made-up test values.
--
-- Not added on purpose: Inv_Master, Inv_Serial and ledger rows; PO
-- Receiving creates them (IMEIs are typed in at receiving).
-- All rows carry sModified = 'WI0020-MPTEST' so they can be found again.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 0. Checks (read only): every reference must exist; IDs must be free
-- ---------------------------------------------------------------------
SELECT 'brand Samsung (00)' AS sCheck, COUNT(*) AS nFound FROM Brand WHERE sBrandIDx = 'C001006' AND sIndstCdx = '00' AND cRecdStat = '1'
UNION ALL SELECT 'models (00)', COUNT(*) FROM Model WHERE sIndstCdx = '00' AND cRecdStat = '1' AND sModelIDx IN ('C0W223121', 'C0W224145', 'GCC224272')
UNION ALL SELECT 'colours', COUNT(*) FROM Color WHERE cRecdStat = '1' AND sColorIDx IN ('C001003', 'C001002', 'C001009')
UNION ALL SELECT 'measure UNITS', COUNT(*) FROM Measure WHERE sMeasurID = 'M0W2028'
UNION ALL SELECT 'category CELLPHONE', COUNT(*) FROM Category WHERE sCategrCd = '0000001' AND cRecdStat = '1'
UNION ALL SELECT 'supplier Samsung Electronics', COUNT(*) FROM AP_Client_Master WHERE sClientID = 'C00000001005' AND cRecdStat = '1'
UNION ALL SELECT 'test IDs already used (expect 0)', COUNT(*) FROM Inventory WHERE sStockIDx LIKE 'ZZMP26%' OR sBarCodex LIKE 'ZZMP-TEST-%';
-- expected: 1, 3, 3, 1, 1, 1, 0

-- ---------------------------------------------------------------------
-- 1. The items
-- ---------------------------------------------------------------------
INSERT INTO Inventory
    (sStockIDx, sBarCodex, sDescript, sBriefDsc, sCategCd1, sBrandIDx, sModelIDx, sColorIDx,
     sMeasurID, sInvTypCd, sIndstCdx, nUnitPrce, nSelPrice, nDiscLev1, nDiscLev2, nDiscLev3,
     nDealrDsc, nMinLevel, nMaxLevel, cComboInv, cWthPromo, cSerialze, cUnitType, cInvStatx,
     nShlfLife, cRecdStat, sModified, dModified)
SELECT * FROM (
    SELECT 'ZZMP26000001' AS sStockIDx, 'ZZMP-TEST-0001' AS sBarCodex, 'TEST SAMSUNG GALAXY A15 4+128 BLACK' AS sDescript, 'TEST A15 BLACK' AS sBriefDsc,
           '0000001' AS sCategCd1, 'C001006' AS sBrandIDx, 'C0W223121' AS sModelIDx, 'C001003' AS sColorIDx,
           'M0W2028' AS sMeasurID, '0002' AS sInvTypCd, '00' AS sIndstCdx, 9990.0000 AS nUnitPrce, 0.00 AS nSelPrice,
           0.00 AS nDiscLev1, 0.00 AS nDiscLev2, 0.00 AS nDiscLev3, 0.00 AS nDealrDsc, 0 AS nMinLevel, 0 AS nMaxLevel,
           '0' AS cComboInv, '0' AS cWthPromo, '1' AS cSerialze, '0' AS cUnitType, '1' AS cInvStatx,
           0 AS nShlfLife, '1' AS cRecdStat, 'WI0020-MPTEST' AS sModified, NOW() AS dModified
    UNION ALL SELECT 'ZZMP26000002', 'ZZMP-TEST-0002', 'TEST SAMSUNG GALAXY A16 4+128 BLUE', 'TEST A16 BLUE',
           '0000001', 'C001006', 'C0W224145', 'C001002', 'M0W2028', '0002', '00', 11990.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '1', '0', '1', 0, '1', 'WI0020-MPTEST', NOW()
    UNION ALL SELECT 'ZZMP26000003', 'ZZMP-TEST-0003', 'TEST SAMSUNG GALAXY A16 5G 4+128 WHITE', 'TEST A16 5G WHITE',
           '0000001', 'C001006', 'GCC224272', 'C001009', 'M0W2028', '0002', '00', 14990.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '1', '0', '1', 0, '1', 'WI0020-MPTEST', NOW()
) t
WHERE NOT EXISTS (SELECT 1 FROM Inventory i  -- CONVERT: the table is latin1, the literals follow the client
                  WHERE i.sStockIDx = CONVERT(t.sStockIDx USING latin1)
                    AND i.sIndstCdx = CONVERT(t.sIndstCdx USING latin1));

-- ---------------------------------------------------------------------
-- 2. Supplier links (so Enter / F3 finds them for Samsung Electronics)
-- ---------------------------------------------------------------------
INSERT INTO inv_supplier (sStockIDx, sIndstCdx, sSupplier, nUnitPrce, nAvePurcx, sSourceNo, cRecdStat)
SELECT i.sStockIDx, i.sIndstCdx, 'C00000001005', i.nUnitPrce, i.nUnitPrce, NULL, '1'
FROM Inventory i
WHERE i.sStockIDx IN ('ZZMP26000001', 'ZZMP26000002', 'ZZMP26000003')
  AND i.sIndstCdx = '00'
  AND NOT EXISTS (SELECT 1 FROM inv_supplier s
                  WHERE s.sStockIDx = i.sStockIDx AND s.sIndstCdx = i.sIndstCdx AND s.sSupplier = 'C00000001005');

-- ---------------------------------------------------------------------
-- 3. Check: 3 items, 3 links
-- ---------------------------------------------------------------------
SELECT i.sStockIDx, i.sBarCodex, i.sDescript, b.sDescript AS sBrand, m.sDescript AS sModel, c.sDescript AS sColor,
       i.nUnitPrce, i.cSerialze, s.sSupplier
FROM Inventory i
LEFT JOIN Brand b ON b.sBrandIDx = i.sBrandIDx AND b.sIndstCdx = i.sIndstCdx
LEFT JOIN Model m ON m.sModelIDx = i.sModelIDx AND m.sIndstCdx = i.sIndstCdx
LEFT JOIN Color c ON c.sColorIDx = i.sColorIDx
LEFT JOIN inv_supplier s ON s.sStockIDx = i.sStockIDx AND s.sIndstCdx = i.sIndstCdx
WHERE i.sModified = 'WI0020-MPTEST';

-- ---------------------------------------------------------------------
-- Undo
-- Before anything is received: the two DELETEs remove the test data.
-- After a receiving is confirmed: do NOT delete (no hard deletes of
-- posted data); deactivate only.
-- ---------------------------------------------------------------------
-- (not received yet)
-- DELETE FROM inv_supplier WHERE sStockIDx IN ('ZZMP26000001', 'ZZMP26000002', 'ZZMP26000003') AND sIndstCdx = '00';
-- DELETE FROM Inventory    WHERE sModified = 'WI0020-MPTEST' AND sStockIDx LIKE 'ZZMP26%';
-- (already received)
-- UPDATE inv_supplier SET cRecdStat = '0' WHERE sStockIDx LIKE 'ZZMP26%' AND sIndstCdx = '00';
-- UPDATE Inventory    SET cRecdStat = '0' WHERE sModified = 'WI0020-MPTEST' AND sStockIDx LIKE 'ZZMP26%';
