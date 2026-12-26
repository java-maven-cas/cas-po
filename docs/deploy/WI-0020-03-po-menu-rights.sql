-- =====================================================================
-- WI-0020 deploy step 03: Purchase Order menu items by user level
-- Type: CONFIGURATION (changes who sees menu items: access control)
-- Status: run on the local test DB gcasys_dbf on 2026-12-08 (owner's
--         request: "Run it on test DB"); After query: 28 rows as expected.
--         Production: only with the data owner's approval (APR needed).
-- Needs: nothing.
--
-- Owner's rule (2026-12-08), Purchasing > Order:
--   New       encoder                                 nUserRght  1
--   Confirm   supervisor                              nUserRght  2
--   Approve   department manager                      nUserRght 16
--   History   encoder, supervisor, department manager nUserRght 19 (1+2+16)
-- User levels (appdriver-constant UserRight): 1 encoder, 2 supervisor,
-- 4 branch manager, 8 area manager, 16 department manager, 32 audit;
-- 64 / 128 system administrators always see everything.
--
-- How cas-app decides (appdriver-agent AccessRules, first match wins):
--   system administrator > the user's own setting (User Manager access
--   panel) > position default (Position Access; a position set up there
--   ignores nUserRght) > nUserRght against the user's level.
-- The menu reads xxxSysMenuOthers.nUserRght first and falls back to
-- xxxSysMenu.nUserRght, so both are set (they agree).
--
-- Before this step (test DB, read 2026-12-08): all four items are 1 in
-- xxxSysMenu and in every xxxSysMenuOthers row (industries 01, 02, 09).
--
-- Effects to know (test DB users, 2026-12-08):
--   * level 4 / 8 users (branch, area managers) see none of the four;
--     add 4 or 8 to a value if they should.
--   * one user has level 5 (1+4): sees New and History.
--   * one user has level 256 (not a defined level): sees none.
-- Hiding a menu item does not change the buttons inside the screens; those
-- have their own rights (User Manager access panel / Position Access).
-- Users get the change at their next sign-in.
-- =====================================================================

-- Before: expect nUserRght 1 everywhere
SELECT 'xxxSysMenu' src, sMenuCDxx, sMenuName, '' sIndstCdx, '' sCategrCd, nUserRght
FROM xxxSysMenu
WHERE sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
UNION ALL
SELECT 'xxxSysMenuOthers', b.sMenuCDxx, a.sMenuName, b.sIndstCdx, b.sCategrCd, b.nUserRght
FROM xxxSysMenuOthers b
JOIN xxxSysMenu a ON a.sMenuCDxx = b.sMenuCDxx
WHERE b.sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
ORDER BY 2, 1, 4, 5;

UPDATE xxxSysMenu
SET nUserRght = CASE sMenuCDxx
                    WHEN '2500000017' THEN 1
                    WHEN '2500000018' THEN 2
                    WHEN '2500000019' THEN 16
                    WHEN '2500000020' THEN 19
                END,
    sModified = 'WI0020-03',
    dModified = NOW()
WHERE sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020');

UPDATE xxxSysMenuOthers
SET nUserRght = CASE sMenuCDxx
                    WHEN '2500000017' THEN 1
                    WHEN '2500000018' THEN 2
                    WHEN '2500000019' THEN 16
                    WHEN '2500000020' THEN 19
                END,
    sModified = 'WI0020-03',
    dModified = NOW()
WHERE sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020');

-- After: expect New 1, Confirm 2, Approve 16, History 19 on every row
SELECT 'xxxSysMenu' src, sMenuCDxx, sMenuName, '' sIndstCdx, '' sCategrCd, nUserRght, sModified
FROM xxxSysMenu
WHERE sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
UNION ALL
SELECT 'xxxSysMenuOthers', b.sMenuCDxx, a.sMenuName, b.sIndstCdx, b.sCategrCd, b.nUserRght, b.sModified
FROM xxxSysMenuOthers b
JOIN xxxSysMenu a ON a.sMenuCDxx = b.sMenuCDxx
WHERE b.sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020')
ORDER BY 2, 1, 4, 5;

-- ---------------------------------------------------------------------
-- Undo: back to 1 (the value every row had before, read 2026-12-08).
-- The rows' earlier sModified / dModified are not restored.
-- On another database, check the "Before" result first: if any row was
-- not 1 there, undo that row by hand to its own earlier value.
-- ---------------------------------------------------------------------
-- UPDATE xxxSysMenu SET nUserRght = 1, dModified = NOW()
--  WHERE sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020') AND sModified = 'WI0020-03';
-- UPDATE xxxSysMenuOthers SET nUserRght = 1, dModified = NOW()
--  WHERE sMenuCDxx IN ('2500000017', '2500000018', '2500000019', '2500000020') AND sModified = 'WI0020-03';
