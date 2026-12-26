-- =====================================================================
-- WI-0020 deploy step 04: Mobile Phone menu rows for industry 00
-- Type: CONFIGURATION (needed wherever cas-app is used for Mobile Phone)
-- Status: NOT RUN. Test DB: run only on the owner's request.
--         Production: only with the data owner's approval (APR needed).
-- Needs: nothing.
--
-- Why: the Industry table says 00 = Mobile Phone, and cas-po now routes
-- 00 to the Mobile Phone controller and screens (2026-12-11). But the menu
-- rows for CELLPHONE (category 0000001) exist only under the OLD code 01
-- (31 rows on the test DB, read 2026-12-11: PO, Receiving, Return,
-- Replacement, Order Cancel, Payment, Supplier Accreditation, Inventory,
-- Clients, Cluster Delivery, Inventory Issuance). This adds the same rows
-- under 00, the same way step 01 did for Motorcycle.
--
-- It only ADDS rows; the 01 rows stay, so integsys keeps working as it
-- does today. Re-running it adds nothing (NOT EXISTS guard). Menu rights
-- (nUserRght) are copied as they are, so the PO items keep step 03's
-- levels (New 1, Confirm 2, Approve 16, History 19). It is a stopgap until
-- the data owner renumbers the configuration tables.
--
-- Not included: Parameter > User Manager under 00 / 0000001 (step 02 did
-- that for Motorcycle on the owner's request); add it the same way if the
-- owner asks.
--
-- After running: set sys.CAS.Category in GhostRiderCAS.properties to
-- 0000001 (CELLPHONE), restart cas-app, F12 -> Mobile Phone.
-- =====================================================================

-- Before: expect 0 rows under 00 / 0000001, 31 under 01 / 0000001
SELECT sIndstCdx, sCategrCd, COUNT(*) AS nRows
FROM xxxSysMenuOthers
WHERE sIndstCdx IN ('00', '01') AND sCategrCd = '0000001'
GROUP BY sIndstCdx, sCategrCd;

INSERT INTO xxxSysMenuOthers
    (sMenuCDxx, sIndstCdx, sCategrCd, sCmdTypex, sCommandx, sFormName, sObjectNm,
     nUserRght, dCreatedx, cRecdStat, sModified, dModified)
SELECT b.sMenuCDxx, '00', b.sCategrCd, b.sCmdTypex, b.sCommandx, b.sFormName, b.sObjectNm,
       b.nUserRght, CURDATE(), b.cRecdStat, 'WI0020-04', NOW()
FROM xxxSysMenuOthers b
WHERE b.sIndstCdx = '01'
  AND b.sCategrCd = '0000001'
  AND NOT EXISTS (SELECT 1 FROM xxxSysMenuOthers x
                  WHERE x.sMenuCDxx = b.sMenuCDxx
                    AND x.sIndstCdx = '00'
                    AND x.sCategrCd = b.sCategrCd);

-- After: expect 31 under 00 / 0000001 (as many as under 01 / 0000001)
SELECT sIndstCdx, sCategrCd, COUNT(*) AS nRows
FROM xxxSysMenuOthers
WHERE sIndstCdx IN ('00', '01') AND sCategrCd = '0000001'
GROUP BY sIndstCdx, sCategrCd;

-- The PO items Mobile Phone users will see, with their user levels
SELECT b.sMenuCDxx, g.sMenuName AS sGroup, a.sMenuName, b.nUserRght,
       REPLACE(b.sObjectNm, 'ph.com.guanzongroup.integsys.views.', '') AS sScreen
FROM xxxSysMenuOthers b
JOIN xxxSysMenu a ON a.sMenuCDxx = b.sMenuCDxx
LEFT JOIN xxxSysMenu g ON g.sMenuCDxx = a.sMenuGrpx
WHERE b.sIndstCdx = '00' AND b.sCategrCd = '0000001'
  AND b.sObjectNm LIKE '%PurchaseOrder\_%'
ORDER BY b.sMenuCDxx;

-- ---------------------------------------------------------------------
-- Undo (configuration rows only; nothing else refers to them)
-- ---------------------------------------------------------------------
-- DELETE FROM xxxSysMenuOthers
--  WHERE sIndstCdx = '00' AND sCategrCd = '0000001' AND sModified = 'WI0020-04';
