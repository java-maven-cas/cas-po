-- =====================================================================
-- WI-0020 deploy step 01: Motorcycle menu rows for industry 01
-- Type: CONFIGURATION (needed wherever cas-app is used for Motorcycle)
-- Status: run on the local test DB gcasys_dbf on 2026-12-08.
--         Production: only with the data owner's approval (APR needed).
--
-- Why: the Industry table says 01 = Motorcycle, and cas-po / cas-porc
-- use 01. But the menu rows for MC UNIT (0000003) and MC SPAREPARTS
-- (0000004) exist only under the OLD code 02, so cas-app shows no
-- Motorcycle menu under 01. This adds the same rows under 01.
--
-- It only ADDS rows; the 02 rows stay, so integsys keeps working as it
-- does today. Re-running it adds nothing (NOT EXISTS guard). It is a
-- stopgap until the data owner renumbers the configuration tables (see
-- industry-code-fix.sql, DO NOT RUN, for the findings).
--
-- One correction while copying: the MC Receiving > New row (menu
-- 2500000022, 02/0000003) points to DeliverySchedule_EntryControllerMC
-- although its form is DeliveryAcceptance_EntryMC.fxml; cas-porc registers
-- the screen as DeliveryAcceptance_EntryMCController, so the 01 copy uses
-- that name. The 02 row is not changed.
--
-- After running: set sys.CAS.Category in GhostRiderCAS.properties to
-- 0000003 (MC units) or 0000004 (MC spare parts), restart cas-app, F12 ->
-- Motorcycle.
-- =====================================================================

-- Before: should be 0 and 0
SELECT sCategrCd, COUNT(*) AS nRowsUnder01
FROM xxxSysMenuOthers
WHERE sIndstCdx = '01' AND sCategrCd IN ('0000003', '0000004')
GROUP BY sCategrCd;

INSERT INTO xxxSysMenuOthers
    (sMenuCDxx, sIndstCdx, sCategrCd, sCmdTypex, sCommandx, sFormName, sObjectNm,
     nUserRght, dCreatedx, cRecdStat, sModified, dModified)
SELECT b.sMenuCDxx, '01', b.sCategrCd, b.sCmdTypex, b.sCommandx, b.sFormName,
       CASE WHEN b.sObjectNm = 'ph.com.guanzongroup.integsys.views.DeliverySchedule_EntryControllerMC'
                 AND b.sFormName LIKE '%/DeliveryAcceptance_EntryMC.fxml'
            THEN 'ph.com.guanzongroup.integsys.views.DeliveryAcceptance_EntryMCController'
            ELSE b.sObjectNm END,
       b.nUserRght, CURDATE(), b.cRecdStat, 'WI0020', NOW()
FROM xxxSysMenuOthers b
WHERE b.sIndstCdx = '02'
  AND b.sCategrCd IN ('0000003', '0000004')
  AND NOT EXISTS (SELECT 1 FROM xxxSysMenuOthers x
                  WHERE x.sMenuCDxx = b.sMenuCDxx
                    AND x.sIndstCdx = '01'
                    AND x.sCategrCd = b.sCategrCd);

-- After: expect 30 and 30
SELECT sCategrCd, COUNT(*) AS nRowsUnder01
FROM xxxSysMenuOthers
WHERE sIndstCdx = '01' AND sCategrCd IN ('0000003', '0000004')
GROUP BY sCategrCd;

-- The PO and Receiving items MC users will see
SELECT b.sMenuCDxx, g.sMenuName AS sGroup, a.sMenuName,
       REPLACE(b.sObjectNm, 'ph.com.guanzongroup.integsys.views.', '') AS sScreen
FROM xxxSysMenuOthers b
JOIN xxxSysMenu a ON a.sMenuCDxx = b.sMenuCDxx
LEFT JOIN xxxSysMenu g ON g.sMenuCDxx = a.sMenuGrpx
WHERE b.sIndstCdx = '01' AND b.sCategrCd = '0000003'
  AND (b.sObjectNm LIKE '%PurchaseOrder\_%' OR b.sObjectNm LIKE '%DeliveryAcceptance%')
ORDER BY b.sMenuCDxx;

-- ---------------------------------------------------------------------
-- Undo (configuration rows only; nothing else refers to them)
-- ---------------------------------------------------------------------
-- DELETE FROM xxxSysMenuOthers
--  WHERE sIndstCdx = '01' AND sCategrCd IN ('0000003', '0000004') AND sModified = 'WI0020';
