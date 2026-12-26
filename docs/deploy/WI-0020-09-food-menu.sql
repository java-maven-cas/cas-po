-- =====================================================================
-- WI-0020 deploy step 09: Food Purchase Order menus
--   LP - Food (0000008)     under 04 Pedritos Group
--   Monarch - Food (0000009) under 03 Hospitality
-- Type: CONFIGURATION (menu rows and one menu module switch)
-- Status: NOT RUN. Test DB: run only on the owner's request.
--         Production: only with the data owner's and release authority's
--         approval (not covered by APR-0012, which is steps 01-05).
-- Needs: step 03 (the PO user levels are copied from the Motorcycle rows).
--
-- Why (owner 2026-12-12): food POs use categories 0000008 (LP - Food) and
-- 0000009 (Monarch - Food), under the live codes 04 Pedritos Group and
-- 03 Hospitality. The Category table and the stock-issuance menus still use
-- the old codes (LP 05, Monarch 04); these rows use the live codes, as
-- steps 01, 04, 06 and 08 do. cas-po opens its Food screens (whole
-- quantities, owner 2026-12-12; Pedritos print-out) for the integsys menu
-- objects PurchaseOrder_<step>LPController and
-- PurchaseOrder_<step>MonarchFoodController, but no menu row points to them.
--
-- 1. Adds the four Purchasing > Order items (New, Confirm, Approve, History)
--    for each: 8 rows, copied from the Motorcycle rows (01 / 0000003) with
--    MC changed to LP / MonarchFood. Levels stay as step 03 set them
--    (New 1, Confirm 2, Approve 16, History 19).
-- 2. Switches on the Purchasing module (PUR) for 04 Pedritos Group, which
--    has no modules (cas-app shows no menus without it; see step 07).
--    03 Hospitality already has APM, INV and PUR.
--
-- Only ADDS rows; re-running adds nothing (NOT EXISTS guards).
--
-- After running: set sys.CAS.Category in GhostRiderCAS.properties to
-- 0000008 (LP) and F12 -> Pedritos Group, or 0000009 (Monarch) and
-- F12 -> Hospitality; restart cas-app.
-- =====================================================================

-- Before: expect 0 food PO rows, 4 MC source rows, no PUR for 04
SELECT 'Food PO rows' AS sCheck, COUNT(*) AS nRows
FROM xxxSysMenuOthers
WHERE ((sIndstCdx = '04' AND sCategrCd = '0000008') OR (sIndstCdx = '03' AND sCategrCd = '0000009'))
  AND sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
UNION ALL
SELECT 'MC source rows', COUNT(*)
FROM xxxSysMenuOthers
WHERE sIndstCdx = '01' AND sCategrCd = '0000003'
  AND sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
UNION ALL
SELECT 'PUR module for 04', COUNT(*)
FROM xxxSysModulesIndustry WHERE sSysMdlCD = 'PUR' AND sIndstCdx = '04';

-- 1. Menu rows
INSERT INTO xxxSysMenuOthers
    (sMenuCDxx, sIndstCdx, sCategrCd, sCmdTypex, sCommandx, sFormName, sObjectNm,
     nUserRght, dCreatedx, cRecdStat, sModified, dModified)
SELECT b.sMenuCDxx, f.sIndstCdx, f.sCategrCd, b.sCmdTypex, b.sCommandx,
       REPLACE(b.sFormName, 'MC.fxml', CONVERT(CONCAT(f.sKey, '.fxml') USING latin1)),
       REPLACE(b.sObjectNm, 'MCController', CONVERT(CONCAT(f.sKey, 'Controller') USING latin1)),
       b.nUserRght, CURDATE(), b.cRecdStat, 'WI0020-09', NOW()
FROM xxxSysMenuOthers b
JOIN (SELECT '04' AS sIndstCdx, '0000008' AS sCategrCd, 'LP' AS sKey
      UNION ALL SELECT '03', '0000009', 'MonarchFood') f
WHERE b.sIndstCdx = '01'
  AND b.sCategrCd = '0000003'
  AND b.sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
  AND NOT EXISTS (SELECT 1 FROM xxxSysMenuOthers x  -- CONVERT: the table is latin1, the literals follow the client
                  WHERE x.sMenuCDxx = b.sMenuCDxx
                    AND x.sIndstCdx = CONVERT(f.sIndstCdx USING latin1)
                    AND x.sCategrCd = CONVERT(f.sCategrCd USING latin1));

-- 2. Purchasing module for 04 Pedritos Group
INSERT INTO xxxSysModulesIndustry (sSysMdlCD, sIndstCdx, cRecdStat, sModified, dModified)
SELECT 'PUR', '04', '1', 'WI0020-09', NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM xxxSysModulesIndustry x WHERE x.sSysMdlCD = 'PUR' AND x.sIndstCdx = '04');

-- After: expect 8 menu rows (screens PurchaseOrder_<step>LPController under 04,
-- PurchaseOrder_<step>MonarchFoodController under 03) and PUR for 04
SELECT b.sIndstCdx, b.sCategrCd, b.sMenuCDxx, a.sMenuName, b.nUserRght,
       REPLACE(b.sObjectNm, 'ph.com.guanzongroup.integsys.views.', '') AS sScreen, b.sModified
FROM xxxSysMenuOthers b
JOIN xxxSysMenu a ON a.sMenuCDxx = b.sMenuCDxx
WHERE ((b.sIndstCdx = '04' AND b.sCategrCd = '0000008') OR (b.sIndstCdx = '03' AND b.sCategrCd = '0000009'))
  AND b.sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
ORDER BY b.sIndstCdx, b.sMenuCDxx;
SELECT sIndstCdx, sSysMdlCD, cRecdStat, sModified FROM xxxSysModulesIndustry WHERE sIndstCdx IN ('03', '04') ORDER BY 1, 2;

-- ---------------------------------------------------------------------
-- Undo (configuration rows only; nothing else refers to them)
-- ---------------------------------------------------------------------
-- DELETE FROM xxxSysMenuOthers
--  WHERE sModified = 'WI0020-09'
--    AND ((sIndstCdx = '04' AND sCategrCd = '0000008') OR (sIndstCdx = '03' AND sCategrCd = '0000009'));
-- DELETE FROM xxxSysModulesIndustry WHERE sIndstCdx = '04' AND sModified = 'WI0020-09';
