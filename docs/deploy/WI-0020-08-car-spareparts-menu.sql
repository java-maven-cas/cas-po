-- =====================================================================
-- WI-0020 deploy step 08: Car Spare Parts Purchase Order menu rows (02, 05, 06)
-- Type: CONFIGURATION (needed wherever cas-app is used for Car Spare Parts POs)
-- Status: NOT RUN. Test DB: run only on the owner's request.
--         Production: only with the data owner's and release authority's
--         approval (not covered by APR-0012, which is steps 01-05).
-- Needs: step 03 (user levels copied from the MC Spare Parts rows) and
--        step 07 (05 Nissan needs the Purchasing module switched on).
--
-- Why: Spare Parts follow the rules of their unit industry (owner
-- 2026-12-11): MC Spare Parts (01 / 0000004) already has its menu and the
-- Motorcycle rules; Car Spare Parts uses the Vehicle rules, but no menu row
-- points to its screens (integsys objects PurchaseOrder_<step>SPCarController,
-- served by cas-po's shared spare-parts screens). This adds the four
-- Purchasing > Order items (New, Confirm, Approve, History) under
-- CAR SPAREPARTS (category 0000006) for each Vehicle code: 12 rows, copied
-- from the MC Spare Parts rows (01 / 0000004) with SPMC changed to SPCar.
-- User levels stay as step 03 set them (New 1, Confirm 2, Approve 16,
-- History 19).
--
-- Only ADDS rows; re-running adds nothing (NOT EXISTS guard).
-- Note: the Category table still tags CAR SPAREPARTS 0000006 with the old
-- code 03; the menu rows use the live codes, as steps 01, 04 and 06 do.
--
-- After running: set sys.CAS.Category in GhostRiderCAS.properties to
-- 0000006 (CAR SPAREPARTS), restart cas-app, F12 -> Auto Group - Honda Cars
-- (or Nissan / Any).
-- =====================================================================

-- Before: expect 0 PO rows under 02 / 05 / 06 for 0000006, and 4 MC Spare Parts source rows
SELECT 'Car SP PO rows' AS sCheck, COUNT(*) AS nRows
FROM xxxSysMenuOthers
WHERE sIndstCdx IN ('02', '05', '06') AND sCategrCd = '0000006'
  AND sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
UNION ALL
SELECT 'MC SP source rows', COUNT(*)
FROM xxxSysMenuOthers
WHERE sIndstCdx = '01' AND sCategrCd = '0000004'
  AND sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020');

INSERT INTO xxxSysMenuOthers
    (sMenuCDxx, sIndstCdx, sCategrCd, sCmdTypex, sCommandx, sFormName, sObjectNm,
     nUserRght, dCreatedx, cRecdStat, sModified, dModified)
SELECT b.sMenuCDxx, i.sIndstCdx, '0000006', b.sCmdTypex, b.sCommandx,
       REPLACE(b.sFormName, 'SPMC.fxml', 'SPCar.fxml'),
       REPLACE(b.sObjectNm, 'SPMCController', 'SPCarController'),
       b.nUserRght, CURDATE(), b.cRecdStat, 'WI0020-08', NOW()
FROM xxxSysMenuOthers b
JOIN (SELECT '02' AS sIndstCdx UNION ALL SELECT '05' UNION ALL SELECT '06') i
WHERE b.sIndstCdx = '01'
  AND b.sCategrCd = '0000004'
  AND b.sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
  AND NOT EXISTS (SELECT 1 FROM xxxSysMenuOthers x
                  WHERE x.sMenuCDxx = b.sMenuCDxx
                    AND x.sIndstCdx = CONVERT(i.sIndstCdx USING latin1)
                    AND x.sCategrCd = '0000006');

-- After: expect 12 rows (4 per code), screens PurchaseOrder_<step>SPCarController,
-- levels New 1, Confirm 2, Approve 16, History 19
SELECT b.sIndstCdx, b.sMenuCDxx, a.sMenuName, b.nUserRght,
       REPLACE(b.sObjectNm, 'ph.com.guanzongroup.integsys.views.', '') AS sScreen, b.sModified
FROM xxxSysMenuOthers b
JOIN xxxSysMenu a ON a.sMenuCDxx = b.sMenuCDxx
WHERE b.sIndstCdx IN ('02', '05', '06') AND b.sCategrCd = '0000006'
  AND b.sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
ORDER BY b.sIndstCdx, b.sMenuCDxx;

-- ---------------------------------------------------------------------
-- Undo (configuration rows only; nothing else refers to them)
-- ---------------------------------------------------------------------
-- DELETE FROM xxxSysMenuOthers
--  WHERE sIndstCdx IN ('02', '05', '06') AND sCategrCd = '0000006' AND sModified = 'WI0020-08';
