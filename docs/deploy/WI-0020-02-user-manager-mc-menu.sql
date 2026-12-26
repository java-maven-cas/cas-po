-- =====================================================================
-- WI-0020 deploy step 02: User Manager in the Motorcycle menu
-- Type: CONFIGURATION
-- Status: run on the local test DB gcasys_dbf on 2026-12-08 (owner's
--         request: "Add it to MC menu").
--         Production: only with the data owner's approval (APR needed).
-- Needs: nothing (independent of step 01, but usually run after it).
--
-- Why: Parameter > User Manager (menu 2500000051, cas-security's
-- UserManagement_Controller) has rows only with category '0'. cas-app
-- matches the menu category exactly (sys.CAS.Category), so under
-- Motorcycle (01 with 0000003 or 0000004) User Manager does not show;
-- it shows only under Main Office (08), where the filter is dropped.
--
-- This copies the 01 / '0' row to 01 / 0000003 (MC units) and
-- 01 / 0000004 (MC spare parts): same screen, same user rights
-- (nUserRght copied, not changed). Only ADDS rows; re-running adds
-- nothing (NOT EXISTS guard). The other Parameter items are not copied.
-- Who may open it is unchanged: the copied nUserRght plus cas-app's
-- access rules (system administrators always; others by level/template).
-- =====================================================================

-- Before: the source row (expect 1) and the copies (expect 0)
SELECT sMenuCDxx, sIndstCdx, sCategrCd, sObjectNm, nUserRght, cRecdStat
FROM xxxSysMenuOthers
WHERE sMenuCDxx = '2500000051' AND sIndstCdx = '01';

INSERT INTO xxxSysMenuOthers
    (sMenuCDxx, sIndstCdx, sCategrCd, sCmdTypex, sCommandx, sFormName, sObjectNm,
     nUserRght, dCreatedx, cRecdStat, sModified, dModified)
SELECT b.sMenuCDxx, b.sIndstCdx, c.sCategrCd, b.sCmdTypex, b.sCommandx, b.sFormName, b.sObjectNm,
       b.nUserRght, CURDATE(), b.cRecdStat, 'WI0020-02', NOW()
FROM xxxSysMenuOthers b
JOIN (SELECT '0000003' AS sCategrCd UNION ALL SELECT '0000004') c
WHERE b.sMenuCDxx = '2500000051'
  AND b.sIndstCdx = '01'
  AND b.sCategrCd = '0'
  AND NOT EXISTS (SELECT 1 FROM xxxSysMenuOthers x
                  WHERE x.sMenuCDxx = b.sMenuCDxx
                    AND x.sIndstCdx = '01'
                    AND x.sCategrCd = c.sCategrCd);

-- After: expect the '0' row plus 0000003 and 0000004
SELECT sMenuCDxx, sIndstCdx, sCategrCd, sObjectNm, nUserRght, cRecdStat, sModified
FROM xxxSysMenuOthers
WHERE sMenuCDxx = '2500000051' AND sIndstCdx = '01'
ORDER BY sCategrCd;

-- ---------------------------------------------------------------------
-- Undo (configuration rows only)
-- ---------------------------------------------------------------------
-- DELETE FROM xxxSysMenuOthers
--  WHERE sMenuCDxx = '2500000051' AND sIndstCdx = '01'
--    AND sCategrCd IN ('0000003', '0000004') AND sModified = 'WI0020-02';
