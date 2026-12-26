-- =====================================================================
-- WI-0020 TEST DATA: Appliances, Purchase Order (industry 11, APPLIANCES 0000002)
-- Type: DUMMY DATA. TEST / STAGING DATABASES ONLY. NEVER PRODUCTION.
-- Needs: deploy/WI-0020-10-appliances-industry.sql (industry 11 and its menu).
-- Status: NOT RUN. Run only on the owner's request (owner 2026-12-12:
--         "Yes, add them").
--
-- The test DB has no brands, models or items for 11 (read 2026-12-12).
-- Adds:
--   brand  ZZAP001 TEST LG, ZZAP002 TEST CARRIER (industry 11)
--   model  ZZAP26001..003 (2026)
--   item   ZZAP26000001..003, category APPLIANCES 0000002, serialized,
--          on existing colours and the active "piece/s" measure (M0W1001;
--          UNITS M0W2028 is inactive on the test DB)
-- and links them to existing active suppliers: LG Electronics Philippines,
-- Inc. (C0W111000001) for LG, Concepcion Durables, Inc. (C0W124000002) for
-- Carrier. Prices are made-up test values.
--
-- Not added on purpose: Inv_Master, Inv_Serial and ledger rows; PO
-- Receiving creates them (serial numbers are typed in there).
-- All rows carry sModified = 'WI0020-APTEST'.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 0. Checks (read only): every reference must exist; IDs must be free
-- ---------------------------------------------------------------------
SELECT 'industry 11' AS sCheck, COUNT(*) AS nFound FROM Industry WHERE sIndstCdx = '11' AND cRecdStat = '1'
UNION ALL SELECT 'colours', COUNT(*) FROM Color WHERE cRecdStat = '1' AND sColorIDx IN ('C001003', 'C001009', 'C001001')
UNION ALL SELECT 'measure piece/s', COUNT(*) FROM Measure WHERE sMeasurID = 'M0W1001' AND cRecdStat = '1'
UNION ALL SELECT 'category APPLIANCES', COUNT(*) FROM Category WHERE sCategrCd = '0000002' AND cRecdStat = '1'
UNION ALL SELECT 'suppliers LG / Concepcion', COUNT(*) FROM AP_Client_Master WHERE sClientID IN ('C0W111000001', 'C0W124000002') AND cRecdStat = '1'
UNION ALL SELECT 'test brand IDs used (expect 0)', COUNT(*) FROM Brand WHERE sBrandIDx LIKE 'ZZAP%'
UNION ALL SELECT 'test model IDs used (expect 0)', COUNT(*) FROM Model WHERE sModelIDx LIKE 'ZZAP%'
UNION ALL SELECT 'test item IDs used (expect 0)', COUNT(*) FROM Inventory WHERE sStockIDx LIKE 'ZZAP%' OR sBarCodex LIKE 'ZZAP-TEST-%';
-- expected: 1, 3, 1, 1, 2, 0, 0, 0

-- ---------------------------------------------------------------------
-- 1. Brands
-- ---------------------------------------------------------------------
INSERT INTO Brand (sBrandIDx, sDescript, sBrandCde, sIndstCdx, cRecdStat, sModified, dModified)
SELECT * FROM (
    SELECT 'ZZAP001' AS sBrandIDx, 'TEST LG' AS sDescript, 'ZZLG' AS sBrandCde, '11' AS sIndstCdx, '1' AS cRecdStat, 'WI0020-APTEST' AS sModified, NOW() AS dModified
    UNION ALL SELECT 'ZZAP002', 'TEST CARRIER', 'ZZCARRIER', '11', '1', 'WI0020-APTEST', NOW()
) t
WHERE NOT EXISTS (SELECT 1 FROM Brand b  -- CONVERT: the table is latin1, the literals follow the client
                  WHERE b.sBrandIDx = CONVERT(t.sBrandIDx USING latin1)
                    AND b.sIndstCdx = CONVERT(t.sIndstCdx USING latin1));

-- ---------------------------------------------------------------------
-- 2. Models
-- ---------------------------------------------------------------------
INSERT INTO Model (sModelIDx, sModelCde, sDescript, nMfgYearx, sMainModl, sBrandIDx, sIndstCdx, cEndOfLfe, cRecdStat, sModified, dModified)
SELECT * FROM (
    SELECT 'ZZAP26001' AS sModelIDx, 'ZZ-REF-9CU' AS sModelCde, 'TEST REFRIGERATOR 9 CU FT INVERTER' AS sDescript, 2026 AS nMfgYearx, NULL AS sMainModl,
           'ZZAP001' AS sBrandIDx, '11' AS sIndstCdx, '0' AS cEndOfLfe, '1' AS cRecdStat, 'WI0020-APTEST' AS sModified, NOW() AS dModified
    UNION ALL SELECT 'ZZAP26002', 'ZZ-WASH-8KG', 'TEST WASHING MACHINE 8 KG', 2026, NULL, 'ZZAP001', '11', '0', '1', 'WI0020-APTEST', NOW()
    UNION ALL SELECT 'ZZAP26003', 'ZZ-AC-1HP', 'TEST WINDOW AIRCON 1 HP INVERTER', 2026, NULL, 'ZZAP002', '11', '0', '1', 'WI0020-APTEST', NOW()
) t
WHERE NOT EXISTS (SELECT 1 FROM Model m
                  WHERE m.sModelIDx = CONVERT(t.sModelIDx USING latin1)
                    AND m.sIndstCdx = CONVERT(t.sIndstCdx USING latin1));

-- ---------------------------------------------------------------------
-- 3. The items
-- ---------------------------------------------------------------------
INSERT INTO Inventory
    (sStockIDx, sBarCodex, sDescript, sBriefDsc, sCategCd1, sBrandIDx, sModelIDx, sColorIDx,
     sMeasurID, sInvTypCd, sIndstCdx, nUnitPrce, nSelPrice, nDiscLev1, nDiscLev2, nDiscLev3,
     nDealrDsc, nMinLevel, nMaxLevel, cComboInv, cWthPromo, cSerialze, cUnitType, cInvStatx,
     nShlfLife, cRecdStat, sModified, dModified)
SELECT * FROM (
    SELECT 'ZZAP26000001' AS sStockIDx, 'ZZAP-TEST-0001' AS sBarCodex, 'TEST LG REFRIGERATOR 9 CU FT SILVER' AS sDescript, 'TEST REF SILVER' AS sBriefDsc,
           '0000002' AS sCategCd1, 'ZZAP001' AS sBrandIDx, 'ZZAP26001' AS sModelIDx, 'C001001' AS sColorIDx,
           'M0W1001' AS sMeasurID, '0002' AS sInvTypCd, '11' AS sIndstCdx, 28500.0000 AS nUnitPrce, 0.00 AS nSelPrice,
           0.00 AS nDiscLev1, 0.00 AS nDiscLev2, 0.00 AS nDiscLev3, 0.00 AS nDealrDsc, 0 AS nMinLevel, 0 AS nMaxLevel,
           '0' AS cComboInv, '0' AS cWthPromo, '1' AS cSerialze, '0' AS cUnitType, '1' AS cInvStatx,
           0 AS nShlfLife, '1' AS cRecdStat, 'WI0020-APTEST' AS sModified, NOW() AS dModified
    UNION ALL SELECT 'ZZAP26000002', 'ZZAP-TEST-0002', 'TEST LG WASHING MACHINE 8 KG WHITE', 'TEST WASHER WHITE',
           '0000002', 'ZZAP001', 'ZZAP26002', 'C001009', 'M0W1001', '0002', '11', 15900.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '1', '0', '1', 0, '1', 'WI0020-APTEST', NOW()
    UNION ALL SELECT 'ZZAP26000003', 'ZZAP-TEST-0003', 'TEST CARRIER WINDOW AIRCON 1 HP BLACK', 'TEST AIRCON BLACK',
           '0000002', 'ZZAP002', 'ZZAP26003', 'C001003', 'M0W1001', '0002', '11', 21500.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '1', '0', '1', 0, '1', 'WI0020-APTEST', NOW()
) t
WHERE NOT EXISTS (SELECT 1 FROM Inventory i
                  WHERE i.sStockIDx = CONVERT(t.sStockIDx USING latin1)
                    AND i.sIndstCdx = CONVERT(t.sIndstCdx USING latin1));

-- ---------------------------------------------------------------------
-- 4. Supplier links (so Enter / F3 and the suggestions find them)
-- ---------------------------------------------------------------------
INSERT INTO inv_supplier (sStockIDx, sIndstCdx, sSupplier, nUnitPrce, nAvePurcx, sSourceNo, cRecdStat)
SELECT i.sStockIDx, i.sIndstCdx, IF(i.sBrandIDx = 'ZZAP002', 'C0W124000002', 'C0W111000001'), i.nUnitPrce, i.nUnitPrce, NULL, '1'
FROM Inventory i
WHERE i.sStockIDx IN ('ZZAP26000001', 'ZZAP26000002', 'ZZAP26000003')
  AND i.sModified = 'WI0020-APTEST'
  AND NOT EXISTS (SELECT 1 FROM inv_supplier s
                  WHERE s.sStockIDx = i.sStockIDx AND s.sIndstCdx = i.sIndstCdx);

-- ---------------------------------------------------------------------
-- 5. Check: 3 items, each with its brand, model, colour and supplier
-- ---------------------------------------------------------------------
SELECT i.sIndstCdx, i.sStockIDx, i.sBarCodex, b.sDescript AS sBrand, m.sDescript AS sModel, c.sDescript AS sColor,
       i.nUnitPrce, i.cSerialze, s.sSupplier
FROM Inventory i
LEFT JOIN Brand b ON b.sBrandIDx = i.sBrandIDx AND b.sIndstCdx = i.sIndstCdx
LEFT JOIN Model m ON m.sModelIDx = i.sModelIDx AND m.sIndstCdx = i.sIndstCdx
LEFT JOIN Color c ON c.sColorIDx = i.sColorIDx
LEFT JOIN inv_supplier s ON s.sStockIDx = i.sStockIDx AND s.sIndstCdx = i.sIndstCdx
WHERE i.sModified = 'WI0020-APTEST'
ORDER BY i.sStockIDx;

-- ---------------------------------------------------------------------
-- Undo
-- Before anything is received: the DELETEs remove the test data.
-- After a receiving is confirmed: do NOT delete; deactivate only.
-- ---------------------------------------------------------------------
-- (not received yet)
-- DELETE FROM inv_supplier WHERE sStockIDx IN ('ZZAP26000001', 'ZZAP26000002', 'ZZAP26000003');
-- DELETE FROM Inventory    WHERE sModified = 'WI0020-APTEST' AND sStockIDx LIKE 'ZZAP26%';
-- DELETE FROM Model        WHERE sModified = 'WI0020-APTEST' AND sModelIDx LIKE 'ZZAP26%';
-- DELETE FROM Brand        WHERE sModified = 'WI0020-APTEST' AND sBrandIDx LIKE 'ZZAP%';
-- (already received)
-- UPDATE inv_supplier SET cRecdStat = '0' WHERE sStockIDx LIKE 'ZZAP26%';
-- UPDATE Inventory    SET cRecdStat = '0' WHERE sModified = 'WI0020-APTEST' AND sStockIDx LIKE 'ZZAP26%';
-- UPDATE Model        SET cRecdStat = '0' WHERE sModified = 'WI0020-APTEST' AND sModelIDx LIKE 'ZZAP26%';
-- UPDATE Brand        SET cRecdStat = '0' WHERE sModified = 'WI0020-APTEST' AND sBrandIDx LIKE 'ZZAP%';
