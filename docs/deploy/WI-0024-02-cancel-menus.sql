-- =====================================================================
-- WI-0024 deploy step 02: Purchasing > Order Cancel menus for the other PO industries
-- Type: CONFIGURATION (menu rows)
-- Status: RUN on the test DB (gcasys_dbf) 2026-12-23 (owner: "Yes, run both"): before 0 / 3,
--         after 27 rows. NOT run on staging or production.
--         Production: only with the data owner's and release authority's approval.
-- Needs: cas-po WI-0020-06, -08, -09, -10 (those industries' Purchasing menus and
--        modules).
--
-- Why: rules file section 1, PO Cancellation is for all industries and categories.
-- Found 2026-12-23 (test DB, read only): the Order Cancel items (New 2500000034,
-- Confirmation 2500000035, History 2500000036) exist only for 00 / 01 Mobile Phone,
-- 01 / 02 Motorcycle and MC spare parts, and 09 General. Every other industry that
-- has Purchase Order menus has none, although cas-po opens a screen for each
-- (PurchaseOrderScreens, test everyIndustryPOCancellationMenuObjectOpensOneScreen):
--   Car            02, 05, 06 / 0000005  POCancellation_<step>ControllerCar           (units screens)
--   Car spareparts 02, 05, 06 / 0000006  POCancellation_<step>ControllerCar_SP        (General screens)
--   Monarch Food   03 / 0000009          POCancellation_<step>ControllerMonarch_Food  (General screens)
--   LP Food        04 / 0000008          POCancellation_<step>ControllerLP_Food       (General screens)
--   Appliances     11 / 0000002          POCancellation_<step>ControllerAppliance     (units screens)
-- Industry 08 is left out: it has no Purchasing module and no PO menus.
--
-- Adds 27 rows (9 industry / category pairs x 3 items), copied from the Motorcycle
-- rows (01 / 0000003) with MC changed to the key above; the user rights stay as on
-- the source rows. Only ADDS rows; re-running adds nothing (NOT EXISTS guards).
-- =====================================================================

-- Before: expect 0 new-pair rows and 3 MC source rows
SELECT 'Rows for the new pairs' AS sCheck, COUNT(*) AS nRows
FROM xxxSysMenuOthers
WHERE sMenuCDxx IN ('2500000034', '2500000035', '2500000036')
  AND ((sIndstCdx IN ('02', '05', '06') AND sCategrCd IN ('0000005', '0000006'))
    OR (sIndstCdx = '03' AND sCategrCd = '0000009')
    OR (sIndstCdx = '04' AND sCategrCd = '0000008')
    OR (sIndstCdx = '11' AND sCategrCd = '0000002'))
UNION ALL
SELECT 'MC source rows', COUNT(*)
FROM xxxSysMenuOthers
WHERE sIndstCdx = '01' AND sCategrCd = '0000003' AND cRecdStat = '1'
  AND sMenuCDxx IN ('2500000034', '2500000035', '2500000036');

INSERT INTO xxxSysMenuOthers
    (sMenuCDxx, sIndstCdx, sCategrCd, sCmdTypex, sCommandx, sFormName, sObjectNm,
     nUserRght, dCreatedx, cRecdStat, sModified, dModified)
SELECT b.sMenuCDxx, CONVERT(f.sIndstCdx USING latin1), CONVERT(f.sCategrCd USING latin1), b.sCmdTypex, b.sCommandx,
       REPLACE(b.sFormName, 'MC.fxml', CONVERT(CONCAT(f.sKey, '.fxml') USING latin1)),
       REPLACE(b.sObjectNm, 'ControllerMC', CONVERT(CONCAT('Controller', f.sKey) USING latin1)),
       b.nUserRght, CURDATE(), b.cRecdStat, 'WI0024-02', NOW()
FROM xxxSysMenuOthers b
JOIN (SELECT '02' AS sIndstCdx, '0000005' AS sCategrCd, 'Car' AS sKey
      UNION ALL SELECT '05', '0000005', 'Car'
      UNION ALL SELECT '06', '0000005', 'Car'
      UNION ALL SELECT '02', '0000006', 'Car_SP'
      UNION ALL SELECT '05', '0000006', 'Car_SP'
      UNION ALL SELECT '06', '0000006', 'Car_SP'
      UNION ALL SELECT '03', '0000009', 'Monarch_Food'
      UNION ALL SELECT '04', '0000008', 'LP_Food'
      UNION ALL SELECT '11', '0000002', 'Appliance') f
WHERE b.sIndstCdx = '01'
  AND b.sCategrCd = '0000003'
  AND b.cRecdStat = '1'
  AND b.sMenuCDxx IN ('2500000034', '2500000035', '2500000036')
  AND NOT EXISTS (SELECT 1 FROM xxxSysMenuOthers x  -- CONVERT: the table is latin1, the literals follow the client
                  WHERE x.sMenuCDxx = b.sMenuCDxx
                    AND x.sIndstCdx = CONVERT(f.sIndstCdx USING latin1)
                    AND x.sCategrCd = CONVERT(f.sCategrCd USING latin1));

-- After: expect 27 rows, each pointing to POCancellation_<step>Controller<key>
SELECT b.sIndstCdx, b.sCategrCd, b.sMenuCDxx, a.sMenuName, b.nUserRght,
       REPLACE(b.sObjectNm, 'ph.com.guanzongroup.integsys.views.', '') AS sScreen
FROM xxxSysMenuOthers b
JOIN xxxSysMenu a ON a.sMenuCDxx = b.sMenuCDxx
WHERE b.sModified = 'WI0024-02'
ORDER BY b.sIndstCdx, b.sCategrCd, b.sMenuCDxx;

-- Backout:
-- DELETE FROM xxxSysMenuOthers WHERE sModified = 'WI0024-02' AND sMenuCDxx IN ('2500000034', '2500000035', '2500000036');