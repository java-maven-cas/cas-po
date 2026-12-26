-- =====================================================================
-- WI-0020 deploy step 07: switch on the menu modules for Mobile Phone (00)
-- and Auto Group - Nissan (05)
-- Type: CONFIGURATION (decides which menu groups an industry shows)
-- Status: NOT RUN. Test DB: run only on the owner's request.
--         Production: only with the data owner's and release authority's
--         approval (not part of APR-0012).
-- Needs: nothing (steps 04 and 06 add the menu rows this makes visible).
--
-- Why: cas-app (appdriver-agent MenuManager) shows a menu item only when
-- its module (xxxSysMenu.sSysMdlCD) is switched on for the industry in
-- xxxSysModulesIndustry. Test DB, read 2026-12-11:
--   00 Mobile Phone        : no modules   -> NO menus at all, although
--                            step 04 added 31 rows (PUR 22, INV 8, CLT 1)
--   01 Motorcycle          : APM, INV, OTH, PUR
--   02 Auto Group - Honda  : APM, INV, OTH, PUR
--   05 Auto Group - Nissan : no modules   -> no menus (step 06 added 4 PUR rows)
--   06 Auto Group - Any    : PUR
-- This switches on, the same way as Motorcycle shows the same menus:
--   00: PUR (Purchasing) and INV (Inventory)
--   05: PUR (Purchasing)
-- CLT (Clients) is left off for 00, as it is for 01 (MC shows no Clients
-- item either); add it if the owner wants it. Only ADDS rows; re-running
-- adds nothing.
-- =====================================================================

-- Before: expect no rows for 00 and 05
SELECT sIndstCdx, sSysMdlCD, cRecdStat FROM xxxSysModulesIndustry
WHERE sIndstCdx IN ('00', '01', '02', '05', '06') ORDER BY sIndstCdx, sSysMdlCD;

INSERT INTO xxxSysModulesIndustry (sSysMdlCD, sIndstCdx, cRecdStat, sModified, dModified)
SELECT t.sSysMdlCD, t.sIndstCdx, '1', 'WI0020-07', NOW()
FROM (SELECT 'PUR' AS sSysMdlCD, '00' AS sIndstCdx
      UNION ALL SELECT 'INV', '00'
      UNION ALL SELECT 'PUR', '05') t
WHERE NOT EXISTS (SELECT 1 FROM xxxSysModulesIndustry x  -- CONVERT: the table is latin1, the literals follow the client
                  WHERE x.sSysMdlCD = CONVERT(t.sSysMdlCD USING latin1)
                    AND x.sIndstCdx = CONVERT(t.sIndstCdx USING latin1));

-- After: 00 PUR + INV and 05 PUR with sModified WI0020-07
SELECT sIndstCdx, sSysMdlCD, cRecdStat, sModified FROM xxxSysModulesIndustry
WHERE sIndstCdx IN ('00', '05') ORDER BY sIndstCdx, sSysMdlCD;

-- The menus each industry will now show (Purchasing > Order items)
SELECT b.sIndstCdx, b.sCategrCd, a.sMenuName, b.nUserRght
FROM xxxSysMenuOthers b JOIN xxxSysMenu a ON a.sMenuCDxx = b.sMenuCDxx
WHERE b.sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
  AND ((b.sIndstCdx = '00' AND b.sCategrCd = '0000001') OR (b.sIndstCdx = '05' AND b.sCategrCd = '0000005'))
ORDER BY b.sIndstCdx, b.sMenuCDxx;

-- ---------------------------------------------------------------------
-- Undo (configuration rows only)
-- ---------------------------------------------------------------------
-- DELETE FROM xxxSysModulesIndustry WHERE sIndstCdx IN ('00', '05') AND sModified = 'WI0020-07';
