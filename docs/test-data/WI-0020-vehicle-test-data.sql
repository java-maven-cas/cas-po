-- =====================================================================
-- WI-0020 TEST DATA: Vehicle units, Purchase Order (Auto Group 02 / 05 / 06)
-- Type: DUMMY DATA. TEST / STAGING DATABASES ONLY. NEVER PRODUCTION.
-- Needs: deploy/WI-0020-06-vehicle-menu.sql first (menu under 02 / 05 / 06).
-- Status: NOT RUN. Run only on the owner's request (owner 2026-12-11:
--         "Yes, dummy cars").
--
-- The test DB has no brands, models or items for 02 / 05 / 06 (read
-- 2026-12-11). This adds, one per Vehicle code:
--   brand  ZZVH001 TEST HONDA CARS (02), ZZVH002 TEST NISSAN (05),
--          ZZVH003 TEST AUTO ANY (06)
--   model  ZZVH26001..003 (2026)
--   item   ZZVH26000001..003, category CAR UNIT 0000005, serialized,
--          on existing colours and the active "piece/s" measure (M0W1001;
--          UNITS M0W2028 is inactive; changed 2026-12-12, owner: "Yes, move them")
-- and links each item to an existing active supplier: Honda Cars,
-- Pangasinan Inc (M0W205000002) for 02 and 06, Nissan Pangasinan
-- (C00710001074) for 05. Prices are made-up test values.
--
-- Not added on purpose: Inv_Master, Inv_Serial and ledger rows; PO
-- Receiving creates them (engine / chassis numbers are typed in there).
-- All rows carry sModified = 'WI0020-VHTEST' so they can be found again.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 0. Checks (read only): every reference must exist; IDs must be free
-- ---------------------------------------------------------------------
SELECT 'colours' AS sCheck, COUNT(*) AS nFound FROM Color WHERE cRecdStat = '1' AND sColorIDx IN ('C001003', 'C001009', 'C001001')
UNION ALL SELECT 'measure piece/s', COUNT(*) FROM Measure WHERE sMeasurID = 'M0W1001' AND cRecdStat = '1'
UNION ALL SELECT 'category CAR UNIT', COUNT(*) FROM Category WHERE sCategrCd = '0000005' AND cRecdStat = '1'
UNION ALL SELECT 'suppliers Honda Cars / Nissan', COUNT(*) FROM AP_Client_Master WHERE sClientID IN ('M0W205000002', 'C00710001074') AND cRecdStat = '1'
UNION ALL SELECT 'test brand IDs used (expect 0)', COUNT(*) FROM Brand WHERE sBrandIDx LIKE 'ZZVH%'
UNION ALL SELECT 'test model IDs used (expect 0)', COUNT(*) FROM Model WHERE sModelIDx LIKE 'ZZVH%'
UNION ALL SELECT 'test item IDs used (expect 0)', COUNT(*) FROM Inventory WHERE sStockIDx LIKE 'ZZVH%' OR sBarCodex LIKE 'ZZVH-TEST-%';
-- expected: 3, 1, 1, 2, 0, 0, 0

-- ---------------------------------------------------------------------
-- 1. Brands (one per Vehicle code)
-- ---------------------------------------------------------------------
INSERT INTO Brand (sBrandIDx, sDescript, sBrandCde, sIndstCdx, cRecdStat, sModified, dModified)
SELECT * FROM (
    SELECT 'ZZVH001' AS sBrandIDx, 'TEST HONDA CARS' AS sDescript, 'ZZHONDA' AS sBrandCde, '02' AS sIndstCdx, '1' AS cRecdStat, 'WI0020-VHTEST' AS sModified, NOW() AS dModified
    UNION ALL SELECT 'ZZVH002', 'TEST NISSAN', 'ZZNISSAN', '05', '1', 'WI0020-VHTEST', NOW()
    UNION ALL SELECT 'ZZVH003', 'TEST AUTO ANY', 'ZZANY', '06', '1', 'WI0020-VHTEST', NOW()
) t
WHERE NOT EXISTS (SELECT 1 FROM Brand b  -- CONVERT: the table is latin1, the literals follow the client
                  WHERE b.sBrandIDx = CONVERT(t.sBrandIDx USING latin1)
                    AND b.sIndstCdx = CONVERT(t.sIndstCdx USING latin1));

-- ---------------------------------------------------------------------
-- 2. Models
-- ---------------------------------------------------------------------
INSERT INTO Model (sModelIDx, sModelCde, sDescript, nMfgYearx, sMainModl, sBrandIDx, sIndstCdx, cEndOfLfe, cRecdStat, sModified, dModified)
SELECT * FROM (
    SELECT 'ZZVH26001' AS sModelIDx, 'ZZ-CITY-15V' AS sModelCde, 'TEST CITY 1.5 V CVT' AS sDescript, 2026 AS nMfgYearx, NULL AS sMainModl,
           'ZZVH001' AS sBrandIDx, '02' AS sIndstCdx, '0' AS cEndOfLfe, '1' AS cRecdStat, 'WI0020-VHTEST' AS sModified, NOW() AS dModified
    UNION ALL SELECT 'ZZVH26002', 'ZZ-ALMERA-10VL', 'TEST ALMERA 1.0 VL CVT', 2026, NULL, 'ZZVH002', '05', '0', '1', 'WI0020-VHTEST', NOW()
    UNION ALL SELECT 'ZZVH26003', 'ZZ-SEDAN-13', 'TEST SEDAN 1.3 MT', 2026, NULL, 'ZZVH003', '06', '0', '1', 'WI0020-VHTEST', NOW()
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
    SELECT 'ZZVH26000001' AS sStockIDx, 'ZZVH-TEST-0001' AS sBarCodex, 'TEST HONDA CITY 1.5 V CVT BLACK' AS sDescript, 'TEST CITY BLACK' AS sBriefDsc,
           '0000005' AS sCategCd1, 'ZZVH001' AS sBrandIDx, 'ZZVH26001' AS sModelIDx, 'C001003' AS sColorIDx,
           'M0W1001' AS sMeasurID, '0002' AS sInvTypCd, '02' AS sIndstCdx, 1098000.0000 AS nUnitPrce, 0.00 AS nSelPrice,
           0.00 AS nDiscLev1, 0.00 AS nDiscLev2, 0.00 AS nDiscLev3, 0.00 AS nDealrDsc, 0 AS nMinLevel, 0 AS nMaxLevel,
           '0' AS cComboInv, '0' AS cWthPromo, '1' AS cSerialze, '0' AS cUnitType, '1' AS cInvStatx,
           0 AS nShlfLife, '1' AS cRecdStat, 'WI0020-VHTEST' AS sModified, NOW() AS dModified
    UNION ALL SELECT 'ZZVH26000002', 'ZZVH-TEST-0002', 'TEST NISSAN ALMERA 1.0 VL CVT WHITE', 'TEST ALMERA WHITE',
           '0000005', 'ZZVH002', 'ZZVH26002', 'C001009', 'M0W1001', '0002', '05', 899000.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '1', '0', '1', 0, '1', 'WI0020-VHTEST', NOW()
    UNION ALL SELECT 'ZZVH26000003', 'ZZVH-TEST-0003', 'TEST AUTO SEDAN 1.3 MT SILVER', 'TEST SEDAN SILVER',
           '0000005', 'ZZVH003', 'ZZVH26003', 'C001001', 'M0W1001', '0002', '06', 799000.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '1', '0', '1', 0, '1', 'WI0020-VHTEST', NOW()
) t
WHERE NOT EXISTS (SELECT 1 FROM Inventory i
                  WHERE i.sStockIDx = CONVERT(t.sStockIDx USING latin1)
                    AND i.sIndstCdx = CONVERT(t.sIndstCdx USING latin1));

-- ---------------------------------------------------------------------
-- 4. Supplier links (so Enter / F3 and the suggestions find them)
-- ---------------------------------------------------------------------
INSERT INTO inv_supplier (sStockIDx, sIndstCdx, sSupplier, nUnitPrce, nAvePurcx, sSourceNo, cRecdStat)
SELECT i.sStockIDx, i.sIndstCdx, IF(i.sIndstCdx = '05', 'C00710001074', 'M0W205000002'), i.nUnitPrce, i.nUnitPrce, NULL, '1'
FROM Inventory i
WHERE i.sStockIDx IN ('ZZVH26000001', 'ZZVH26000002', 'ZZVH26000003')
  AND i.sModified = 'WI0020-VHTEST'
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
WHERE i.sModified = 'WI0020-VHTEST'
ORDER BY i.sIndstCdx;

-- ---------------------------------------------------------------------
-- Undo
-- Before anything is received: the DELETEs remove the test data.
-- After a receiving is confirmed: do NOT delete (no hard deletes of
-- posted data); deactivate only.
-- ---------------------------------------------------------------------
-- (not received yet)
-- DELETE FROM inv_supplier WHERE sStockIDx IN ('ZZVH26000001', 'ZZVH26000002', 'ZZVH26000003');
-- DELETE FROM Inventory    WHERE sModified = 'WI0020-VHTEST' AND sStockIDx LIKE 'ZZVH26%';
-- DELETE FROM Model        WHERE sModified = 'WI0020-VHTEST' AND sModelIDx LIKE 'ZZVH26%';
-- DELETE FROM Brand        WHERE sModified = 'WI0020-VHTEST' AND sBrandIDx LIKE 'ZZVH%';
-- (already received)
-- UPDATE inv_supplier SET cRecdStat = '0' WHERE sStockIDx LIKE 'ZZVH26%';
-- UPDATE Inventory    SET cRecdStat = '0' WHERE sModified = 'WI0020-VHTEST' AND sStockIDx LIKE 'ZZVH26%';
-- UPDATE Model        SET cRecdStat = '0' WHERE sModified = 'WI0020-VHTEST' AND sModelIDx LIKE 'ZZVH26%';
-- UPDATE Brand        SET cRecdStat = '0' WHERE sModified = 'WI0020-VHTEST' AND sBrandIDx LIKE 'ZZVH%';
