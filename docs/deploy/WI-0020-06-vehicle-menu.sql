-- =====================================================================
-- WI-0020 deploy step 06: Vehicle Purchase Order menu rows (02, 05, 06)
-- Type: CONFIGURATION (needed wherever cas-app is used for Vehicle POs)
-- Status: NOT RUN. Test DB: run only on the owner's request.
--         Production: only with the data owner's and release authority's
--         approval (not covered by APR-0012, which is steps 01-05).
-- Needs: step 03 (the PO user levels are copied from the Motorcycle rows).
--
-- Why: the live Industry table has three Vehicle codes (02 Auto Group -
-- Honda Cars, 05 Auto Group - Nissan, 06 Auto Group - Any), all with the
-- same Vehicle PO (owner 2026-12-11). cas-po opens its Vehicle screens for
-- the integsys menu objects PurchaseOrder_<step>CarController, but no menu
-- row points to them (test DB, read 2026-12-11). This adds the four
-- Purchasing > Order items (New, Confirm, Approve, History) under CAR UNIT
-- (category 0000005) for each of the three codes: 12 rows, copied from the
-- Motorcycle rows (01 / 0000003) with MC changed to Car. User levels stay as
-- step 03 set them (New 1, Confirm 2, Approve 16, History 19).
--
-- Only ADDS rows; re-running adds nothing (NOT EXISTS guard). Other
-- Purchasing menus (Receiving, Return, Cancellation ...) are not added:
-- they belong to other modules' Vehicle phases.
-- Note: the Category table still tags CAR UNIT 0000005 with the old code 03;
-- the menu rows use the live codes, as steps 01 and 04 do.
--
-- After running: set sys.CAS.Category in GhostRiderCAS.properties to
-- 0000005 (CAR UNIT), restart cas-app, F12 -> Auto Group - Honda Cars
-- (or Nissan / Any).
-- =====================================================================

-- Before: expect 0 PO rows under 02 / 05 / 06 for 0000005, and 4 MC source rows
SELECT 'Vehicle PO rows' AS sCheck, COUNT(*) AS nRows
FROM xxxSysMenuOthers
WHERE sIndstCdx IN ('02', '05', '06') AND sCategrCd = '0000005'
  AND sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
UNION ALL
SELECT 'MC source rows', COUNT(*)
FROM xxxSysMenuOthers
WHERE sIndstCdx = '01' AND sCategrCd = '0000003'
  AND sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020');

INSERT INTO xxxSysMenuOthers
    (sMenuCDxx, sIndstCdx, sCategrCd, sCmdTypex, sCommandx, sFormName, sObjectNm,
     nUserRght, dCreatedx, cRecdStat, sModified, dModified)
SELECT b.sMenuCDxx, i.sIndstCdx, '0000005', b.sCmdTypex, b.sCommandx,
       REPLACE(b.sFormName, 'MC.fxml', 'Car.fxml'),
       REPLACE(b.sObjectNm, 'MCController', 'CarController'),
       b.nUserRght, CURDATE(), b.cRecdStat, 'WI0020-06', NOW()
FROM xxxSysMenuOthers b
JOIN (SELECT '02' AS sIndstCdx UNION ALL SELECT '05' UNION ALL SELECT '06') i
WHERE b.sIndstCdx = '01'
  AND b.sCategrCd = '0000003'
  AND b.sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
  AND NOT EXISTS (SELECT 1 FROM xxxSysMenuOthers x
                  WHERE x.sMenuCDxx = b.sMenuCDxx
                    AND x.sIndstCdx = CONVERT(i.sIndstCdx USING latin1)
                    AND x.sCategrCd = '0000005');

-- After: expect 12 rows (4 per code), screens PurchaseOrder_<step>CarController,
-- levels New 1, Confirm 2, Approve 16, History 19
SELECT b.sIndstCdx, b.sMenuCDxx, a.sMenuName, b.nUserRght,
       REPLACE(b.sObjectNm, 'ph.com.guanzongroup.integsys.views.', '') AS sScreen, b.sModified
FROM xxxSysMenuOthers b
JOIN xxxSysMenu a ON a.sMenuCDxx = b.sMenuCDxx
WHERE b.sIndstCdx IN ('02', '05', '06') AND b.sCategrCd = '0000005'
  AND b.sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
ORDER BY b.sIndstCdx, b.sMenuCDxx;

-- ---------------------------------------------------------------------
-- Undo (configuration rows only; nothing else refers to them)
-- ---------------------------------------------------------------------
-- DELETE FROM xxxSysMenuOthers
--  WHERE sIndstCdx IN ('02', '05', '06') AND sCategrCd = '0000005' AND sModified = 'WI0020-06';
