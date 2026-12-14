-- =====================================================================
-- WI-0020 deploy step 10: Appliances industry (code 11) and its PO menu
-- Type: MASTER DATA + CONFIGURATION (a new Industry row, menu modules, menu rows)
-- Status: NOT RUN. Test DB: run only on the owner's request.
--         Production: only with the data owner's and release authority's
--         approval (not covered by APR-0012, which is steps 01-05). A new
--         industry code is master data: the data owner must agree to it.
-- Needs: step 03 (the PO user levels are copied from the Motorcycle rows).
--
-- Why (owner 2026-12-12: "create industry code for appliance and use 0000002
-- category"): Appliances are a separate industry (PO-ISS-04) with no code in
-- the live Industry table (00-10 used). Code 11 is the next free code and
-- is the one cas-po already uses for Appliances (POCancellationValidatorFactory).
-- Category APPLIANCES 0000002 still carries the old code 07 in the Category
-- table (as the stock-issuance menus do); that table is not changed here.
--
-- 1. Industry 11 "Appliances", an industry (cIsIndstr 1) like 00-06, with
--    no company list (sCompnyID empty, as 00-07 and 10 have).
-- 2. Menu modules for 11: Purchasing (PUR) and Inventory (INV), as step 07
--    gave Mobile Phone. Without them cas-app shows 11 no menus.
-- 3. The four Purchasing > Order items (New, Confirm, Approve, History)
--    under APPLIANCES 0000002: 4 rows, copied from the Motorcycle rows
--    (01 / 0000003) with MC changed to Appliances (cas-po's shared barcode
--    screens, integsys PurchaseOrder_<step>AppliancesController). Levels
--    stay as step 03 set them (New 1, Confirm 2, Approve 16, History 19).
--
-- Only ADDS rows; re-running adds nothing (NOT EXISTS guards).
--
-- After running: set sys.CAS.Category in GhostRiderCAS.properties to
-- 0000002 (APPLIANCES), restart cas-app, F12 -> Appliances.
-- =====================================================================

-- Before: expect no industry 11, no modules for 11, 0 Appliances PO rows, 4 MC source rows
SELECT 'industry 11' AS sCheck, COUNT(*) AS nRows FROM Industry WHERE sIndstCdx = '11'
UNION ALL SELECT 'modules for 11', COUNT(*) FROM xxxSysModulesIndustry WHERE sIndstCdx = '11'
UNION ALL SELECT 'Appliances PO rows', COUNT(*) FROM xxxSysMenuOthers
          WHERE sIndstCdx = '11' AND sCategrCd = '0000002'
            AND sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
UNION ALL SELECT 'MC source rows', COUNT(*) FROM xxxSysMenuOthers
          WHERE sIndstCdx = '01' AND sCategrCd = '0000003'
            AND sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
UNION ALL SELECT 'category APPLIANCES', COUNT(*) FROM Category WHERE sCategrCd = '0000002' AND cRecdStat = '1';
-- expected: 0, 0, 0, 4, 1

-- 1. The industry
INSERT INTO Industry (sIndstCdx, sDescript, sCompnyID, cIsIndstr, cRecdStat, sModified, dModified)
SELECT '11', 'Appliances', '', '1', '1', 'WI0020-10', NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM Industry WHERE sIndstCdx = '11');

-- 2. Menu modules
INSERT INTO xxxSysModulesIndustry (sSysMdlCD, sIndstCdx, cRecdStat, sModified, dModified)
SELECT t.sSysMdlCD, '11', '1', 'WI0020-10', NOW()
FROM (SELECT 'PUR' AS sSysMdlCD UNION ALL SELECT 'INV') t
WHERE NOT EXISTS (SELECT 1 FROM xxxSysModulesIndustry x  -- CONVERT: the table is latin1, the literals follow the client
                  WHERE x.sSysMdlCD = CONVERT(t.sSysMdlCD USING latin1) AND x.sIndstCdx = '11');

-- 3. Menu rows
INSERT INTO xxxSysMenuOthers
    (sMenuCDxx, sIndstCdx, sCategrCd, sCmdTypex, sCommandx, sFormName, sObjectNm,
     nUserRght, dCreatedx, cRecdStat, sModified, dModified)
SELECT b.sMenuCDxx, '11', '0000002', b.sCmdTypex, b.sCommandx,
       REPLACE(b.sFormName, 'MC.fxml', 'Appliances.fxml'),
       REPLACE(b.sObjectNm, 'MCController', 'AppliancesController'),
       b.nUserRght, CURDATE(), b.cRecdStat, 'WI0020-10', NOW()
FROM xxxSysMenuOthers b
WHERE b.sIndstCdx = '01'
  AND b.sCategrCd = '0000003'
  AND b.sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
  AND NOT EXISTS (SELECT 1 FROM xxxSysMenuOthers x
                  WHERE x.sMenuCDxx = b.sMenuCDxx AND x.sIndstCdx = '11' AND x.sCategrCd = '0000002');

-- After: industry 11, PUR + INV, 4 menu rows (PurchaseOrder_<step>AppliancesController)
SELECT sIndstCdx, sDescript, cIsIndstr, cRecdStat, sModified FROM Industry WHERE sIndstCdx = '11';
SELECT sIndstCdx, sSysMdlCD, cRecdStat, sModified FROM xxxSysModulesIndustry WHERE sIndstCdx = '11' ORDER BY sSysMdlCD;
SELECT b.sIndstCdx, b.sCategrCd, b.sMenuCDxx, a.sMenuName, b.nUserRght,
       REPLACE(b.sObjectNm, 'ph.com.guanzongroup.integsys.views.', '') AS sScreen, b.sModified
FROM xxxSysMenuOthers b
JOIN xxxSysMenu a ON a.sMenuCDxx = b.sMenuCDxx
WHERE b.sIndstCdx = '11' AND b.sCategrCd = '0000002'
  AND b.sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
ORDER BY b.sMenuCDxx;

-- ---------------------------------------------------------------------
-- Undo (only before any transaction, user or item uses industry 11)
-- ---------------------------------------------------------------------
-- DELETE FROM xxxSysMenuOthers      WHERE sIndstCdx = '11' AND sModified = 'WI0020-10';
-- DELETE FROM xxxSysModulesIndustry WHERE sIndstCdx = '11' AND sModified = 'WI0020-10';
-- DELETE FROM Industry              WHERE sIndstCdx = '11' AND sModified = 'WI0020-10';
-- After it is used: deactivate instead (UPDATE ... SET cRecdStat = '0').
