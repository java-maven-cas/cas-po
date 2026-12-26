-- =====================================================================
-- WI-0020 TEST DATA: Motorcycle units, Purchase Order -> PO Receiving
-- Type: DUMMY DATA. TEST / STAGING DATABASES ONLY. NEVER PRODUCTION.
-- Needs: deploy/WI-0020-01-mc-menu.sql first.
-- Status: run on the local test DB gcasys_dbf on 2026-12-08.
--
-- Adds three serialized Motorcycle unit items (industry 01, category
-- 0000003 MC UNIT, brand HONDA) on existing models and colours, and links
-- them to the existing supplier HONDA Phils. Inc. so the PO's Model
-- search (Enter / F3, supplier's items only) finds them. The prices are
-- made-up test values.
--
-- Not added on purpose: Inv_Master, Inv_Serial, serial registration and
-- ledger rows. PO Receiving creates them when the units are received
-- (engine and frame numbers are typed in at receiving).
-- All rows carry sModified = 'WI0020-TEST' so they can be found again.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 0. Checks (read only): every reference must exist; IDs must be free
-- ---------------------------------------------------------------------
SELECT 'brand HONDA (01)' AS sCheck, COUNT(*) AS nFound FROM Brand WHERE sBrandIDx = 'M0W1001' AND sIndstCdx = '01' AND cRecdStat = '1'
UNION ALL SELECT 'models (01)', COUNT(*) FROM Model WHERE sIndstCdx = '01' AND cRecdStat = '1' AND sModelIDx IN ('M15320001', 'M11524001', 'M11519001')
UNION ALL SELECT 'colours', COUNT(*) FROM Color WHERE cRecdStat = '1' AND sColorIDx IN ('C001010', 'C001003', 'C001009')
UNION ALL SELECT 'measure UNITS', COUNT(*) FROM Measure WHERE sMeasurID = 'M0W2028'
UNION ALL SELECT 'category MC UNIT', COUNT(*) FROM Category WHERE sCategrCd = '0000003' AND cRecdStat = '1'
UNION ALL SELECT 'supplier HONDA Phils.', COUNT(*) FROM AP_Client_Master WHERE sClientID = 'M00105000001' AND cRecdStat = '1'
UNION ALL SELECT 'term 45 days', COUNT(*) FROM Term WHERE sDescript LIKE '45 %' AND cRecdStat = '1'
UNION ALL SELECT 'test IDs already used (expect 0)', COUNT(*) FROM Inventory WHERE sStockIDx LIKE 'ZZMC26%' OR sBarCodex LIKE 'ZZMC-TEST-%';
-- expected: 1, 3, 3, 1, 1, 1, 1, 0

-- ---------------------------------------------------------------------
-- 1. The unit items
-- ---------------------------------------------------------------------
INSERT INTO Inventory
    (sStockIDx, sBarCodex, sDescript, sBriefDsc, sCategCd1, sBrandIDx, sModelIDx, sColorIDx,
     sMeasurID, sInvTypCd, sIndstCdx, nUnitPrce, nSelPrice, nDiscLev1, nDiscLev2, nDiscLev3,
     nDealrDsc, nMinLevel, nMaxLevel, cComboInv, cWthPromo, cSerialze, cUnitType, cInvStatx,
     nShlfLife, cRecdStat, sModified, dModified)
SELECT * FROM (
    SELECT 'ZZMC26000001' AS sStockIDx, 'ZZMC-TEST-0001' AS sBarCodex, 'TEST HONDA CLICK125i RED' AS sDescript, 'TEST CLICK125i RED' AS sBriefDsc,
           '0000003' AS sCategCd1, 'M0W1001' AS sBrandIDx, 'M15320001' AS sModelIDx, 'C001010' AS sColorIDx,
           'M0W2028' AS sMeasurID, '0002' AS sInvTypCd, '01' AS sIndstCdx, 75000.0000 AS nUnitPrce, 0.00 AS nSelPrice,
           0.00 AS nDiscLev1, 0.00 AS nDiscLev2, 0.00 AS nDiscLev3, 0.00 AS nDealrDsc, 0 AS nMinLevel, 0 AS nMaxLevel,
           '0' AS cComboInv, '0' AS cWthPromo, '1' AS cSerialze, '0' AS cUnitType, '1' AS cInvStatx,
           0 AS nShlfLife, '1' AS cRecdStat, 'WI0020-TEST' AS sModified, NOW() AS dModified
    UNION ALL SELECT 'ZZMC26000002', 'ZZMC-TEST-0002', 'TEST HONDA BEAT PREMIUM BLACK', 'TEST BEAT BLACK',
           '0000003', 'M0W1001', 'M11524001', 'C001003', 'M0W2028', '0002', '01', 62000.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '1', '0', '1', 0, '1', 'WI0020-TEST', NOW()
    UNION ALL SELECT 'ZZMC26000003', 'ZZMC-TEST-0003', 'TEST HONDA CLICK 150 WHITE', 'TEST CLICK150 WHITE',
           '0000003', 'M0W1001', 'M11519001', 'C001009', 'M0W2028', '0002', '01', 98000.0000, 0.00,
           0.00, 0.00, 0.00, 0.00, 0, 0, '0', '0', '1', '0', '1', 0, '1', 'WI0020-TEST', NOW()
) t
WHERE NOT EXISTS (SELECT 1 FROM Inventory i  -- CONVERT: the table is latin1, the literals follow the client
                  WHERE i.sStockIDx = CONVERT(t.sStockIDx USING latin1)
                    AND i.sIndstCdx = CONVERT(t.sIndstCdx USING latin1));

-- ---------------------------------------------------------------------
-- 2. Supplier links (so Enter / F3 on Model finds them for HONDA Phils.)
-- ---------------------------------------------------------------------
INSERT INTO inv_supplier (sStockIDx, sIndstCdx, sSupplier, nUnitPrce, nAvePurcx, sSourceNo, cRecdStat)
SELECT i.sStockIDx, i.sIndstCdx, 'M00105000001', i.nUnitPrce, i.nUnitPrce, NULL, '1'
FROM Inventory i
WHERE i.sStockIDx IN ('ZZMC26000001', 'ZZMC26000002', 'ZZMC26000003')
  AND i.sIndstCdx = '01'
  AND NOT EXISTS (SELECT 1 FROM inv_supplier s
                  WHERE s.sStockIDx = i.sStockIDx AND s.sIndstCdx = i.sIndstCdx AND s.sSupplier = 'M00105000001');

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
WHERE i.sModified = 'WI0020-TEST';

-- ---------------------------------------------------------------------
-- Engine / frame numbers to type at receiving (must be unique in
-- industry 01; checked free on 2026-12-08). One pair per unit:
--   WI20-ENG-0001 / WI20-FRM-0001
--   WI20-ENG-0002 / WI20-FRM-0002
--   WI20-ENG-0003 / WI20-FRM-0003  ... and so on
-- ---------------------------------------------------------------------

-- ---------------------------------------------------------------------
-- Undo
-- Before anything is received: the two DELETEs remove the test data.
-- After a receiving is confirmed, the items have stock, serial and ledger
-- rows: do NOT delete (no hard deletes of posted data); deactivate only.
-- ---------------------------------------------------------------------
-- (not received yet)
-- DELETE FROM inv_supplier WHERE sStockIDx IN ('ZZMC26000001', 'ZZMC26000002', 'ZZMC26000003') AND sIndstCdx = '01';
-- DELETE FROM Inventory    WHERE sModified = 'WI0020-TEST' AND sStockIDx LIKE 'ZZMC26%';
-- (already received)
-- UPDATE inv_supplier SET cRecdStat = '0' WHERE sStockIDx LIKE 'ZZMC26%' AND sIndstCdx = '01';
-- UPDATE Inventory    SET cRecdStat = '0' WHERE sModified = 'WI0020-TEST' AND sStockIDx LIKE 'ZZMC26%';
