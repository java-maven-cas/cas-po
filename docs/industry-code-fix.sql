-- =====================================================================
-- DO NOT RUN (2026-12-08, after reading the test DB gcasys_dbf):
-- the old numbering is not limited to these three categories. All of the
-- configuration tables use it (Category, category_level2,
-- xxxclassificationconfig, xxxSysMenuOthers incl. the category '0' rows,
-- xxxSysModulesIndustry): 01 MP, 02 MC, 03 Car, 04 Monarch, 05 LP Food,
-- 07 Appliances. The Industry table and the inventory masters (brand,
-- model, inv_master, inv_serial, inv_serial_registration) use the new one:
-- 00 MP, 01 MC. Moving only these categories would leave MP's generic
-- menu rows under 01 and give 00 no modules. A full renumbering needs the
-- data owner's mapping (Car and Appliances have no obvious new code).
-- Kept only as a record of the first attempt.
-- =====================================================================
-- Industry code fix: Category and menu rows to match the Industry table
-- WI-0020 (APR-0009). DRAFT, 2026-12-08. TEST DATABASE ONLY.
--
-- The problem (test database, 2026-12-08):
--   Industry table: 00 Mobile Phone, 01 Motorcycle, 02 Auto Group - Honda Cars
--   Category:       0000001 CELLPHONE (MP)      sIndstCdx = 01  -> should be 00
--                   0000003 MC UNIT (MC)        sIndstCdx = 02  -> should be 01
--                   0000004 MC SPAREPARTS       sIndstCdx = 02  -> should be 01
--   xxxSysMenuOthers: the PO menu rows of those categories carry the same
--                   old codes (MP screens under 01, MC screens under 02).
--   Likely cause (not verified): Mobile Phone was added as 00 on 2025-11-17
--   and the industries were renumbered, but Category and the menu kept the
--   old numbers.
--
-- What this script changes: ONLY Category.sIndstCdx and
-- xxxSysMenuOthers.sIndstCdx, and only for the categories listed in the
-- mapping (step 2). The fix goes by CATEGORY, not by industry, so a row
-- that is rightly 02 (Honda Cars) is not touched.
--
-- What it does NOT change: transactions and other tables that store
-- sIndstCdx (PO_Master, inventory, approval matrix, ...). Step 1b lists
-- them; whether to move them is the data owner's decision.
--
-- Both tables are shared with integsys and every cas-* module: after the
-- fix, MC menus show under Motorcycle (01) and MP menus under Mobile Phone
-- (00) in integsys too. The data owner must approve before production.
--
-- Run it step by step and read each result. It ends in ROLLBACK; change
-- that to COMMIT only when the checks in step 4 are right.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. Inventory (read only)
-- ---------------------------------------------------------------------
-- 1a. All categories now under industries 00, 01 and 02.
--     Any other category that is also off by one must be added to the
--     mapping in step 2 (e.g. other MP or MC categories).
SELECT sCategrCd, sDescript, sDescCode, sIndstCdx, cRecdStat
FROM Category
WHERE sIndstCdx IN ('00', '01', '02')
ORDER BY sIndstCdx, sCategrCd;

-- 1b. Every table with an sIndstCdx column. Run the statements this
--     produces to see which tables hold the old codes (for the data owner).
SELECT CONCAT('SELECT ''', TABLE_NAME, ''' AS sTable, sIndstCdx, COUNT(*) AS nRows FROM `',
              TABLE_NAME, '` WHERE sIndstCdx IN (''00'', ''01'', ''02'') GROUP BY sIndstCdx;') AS sCountSQL
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND COLUMN_NAME = 'sIndstCdx'
ORDER BY TABLE_NAME;

-- 1c. The menu rows of industries 00, 01 and 02, by category
SELECT b.sIndstCdx, b.sCategrCd, d.sDescCode, COUNT(*) AS nRows
FROM xxxSysMenuOthers b
LEFT JOIN Category d ON d.sCategrCd = b.sCategrCd
WHERE b.sIndstCdx IN ('00', '01', '02')
GROUP BY b.sIndstCdx, b.sCategrCd, d.sDescCode
ORDER BY b.sIndstCdx, b.sCategrCd;

-- 1d. Is the menu module set enabled for Mobile Phone (00)? After the fix
--     the MP menus need it. (01 already has APM, INV, OTH, PUR.)
SELECT sSysMdlCD, sIndstCdx
FROM xxxSysModulesIndustry
WHERE sIndstCdx IN ('00', '01', '02')
ORDER BY sIndstCdx, sSysMdlCD;

-- ---------------------------------------------------------------------
-- 2. The mapping: category -> old code -> new code
--    Add a row for any other category 1a shows as off by one.
-- ---------------------------------------------------------------------
DROP TEMPORARY TABLE IF EXISTS tmp_industry_fix;
CREATE TEMPORARY TABLE tmp_industry_fix (
    sCategrCd VARCHAR(10) NOT NULL PRIMARY KEY,
    sOldIndst VARCHAR(10) NOT NULL,
    sNewIndst VARCHAR(10) NOT NULL
);
INSERT INTO tmp_industry_fix (sCategrCd, sOldIndst, sNewIndst) VALUES
    ('0000001', '01', '00'),   -- CELLPHONE (MP)  -> Mobile Phone
    ('0000003', '02', '01'),   -- MC UNIT         -> Motorcycle
    ('0000004', '02', '01');   -- MC SPAREPARTS   -> Motorcycle

-- 2a. Stop if this returns rows: a menu row already exists under the new
--     code, and moving the old one would duplicate it. Tell the developer.
SELECT o.sMenuCDxx, o.sCategrCd, o.sIndstCdx AS sOldIndst, m.sNewIndst, o.sObjectNm
FROM xxxSysMenuOthers o
JOIN tmp_industry_fix m ON m.sCategrCd = o.sCategrCd AND m.sOldIndst = o.sIndstCdx
WHERE EXISTS (SELECT 1 FROM xxxSysMenuOthers x
              WHERE x.sMenuCDxx = o.sMenuCDxx
                AND x.sCategrCd = o.sCategrCd
                AND x.sIndstCdx = m.sNewIndst);

-- ---------------------------------------------------------------------
-- 3. Back up, then fix
--    The backup tables are real tables (kept after the session) so the
--    change can be undone. CREATE TABLE commits on its own, so the
--    backups are made before the transaction starts.
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS zz_wi0020_bak_category;
CREATE TABLE zz_wi0020_bak_category AS
SELECT c.* FROM Category c
JOIN tmp_industry_fix m ON m.sCategrCd = c.sCategrCd AND m.sOldIndst = c.sIndstCdx;

DROP TABLE IF EXISTS zz_wi0020_bak_menuothers;
CREATE TABLE zz_wi0020_bak_menuothers AS
SELECT o.* FROM xxxSysMenuOthers o
JOIN tmp_industry_fix m ON m.sCategrCd = o.sCategrCd AND m.sOldIndst = o.sIndstCdx;

SELECT COUNT(*) AS nCategories FROM zz_wi0020_bak_category;   -- expect 3
SELECT COUNT(*) AS nMenuRows   FROM zz_wi0020_bak_menuothers; -- compare with 1c

START TRANSACTION;

UPDATE Category c
JOIN tmp_industry_fix m ON m.sCategrCd = c.sCategrCd AND m.sOldIndst = c.sIndstCdx
SET c.sIndstCdx = m.sNewIndst,
    c.sModified = 'SYSTEM',
    c.dModified = NOW();

UPDATE xxxSysMenuOthers o
JOIN tmp_industry_fix m ON m.sCategrCd = o.sCategrCd AND m.sOldIndst = o.sIndstCdx
SET o.sIndstCdx = m.sNewIndst;

-- ---------------------------------------------------------------------
-- 4. Check (inside the transaction)
-- ---------------------------------------------------------------------
-- 4a. The three categories now: 0000001 -> 00, 0000003 and 0000004 -> 01
SELECT sCategrCd, sDescript, sIndstCdx FROM Category
WHERE sCategrCd IN (SELECT sCategrCd FROM tmp_industry_fix);

-- 4b. The PO menu rows: MC screens under 01, MP screens under 00
SELECT b.sMenuCDxx, a.sMenuName, b.sIndstCdx, b.sCategrCd, b.sObjectNm
FROM xxxSysMenuOthers b
JOIN xxxSysMenu a ON a.sMenuCDxx = b.sMenuCDxx
WHERE a.sProdctID = 'CAS'
  AND b.sObjectNm LIKE '%.PurchaseOrder\_%Controller'
ORDER BY b.sIndstCdx, b.sCategrCd, b.sMenuCDxx;

ROLLBACK;   -- change to COMMIT once 4a and 4b are right

-- ---------------------------------------------------------------------
-- After a COMMIT
-- ---------------------------------------------------------------------
-- * If 1d showed no modules for 00, the MP menus stay hidden until the
--   data owner enables them for Mobile Phone (copy 01's rows to 00).
-- * In cas-app, log in as Motorcycle (01) with category MC UNIT
--   (0000003) for the MC unit screens, or MC SPAREPARTS (0000004) for the
--   MC spare-parts screens. Both get the Motorcycle PO rules.
-- * Keep the zz_wi0020_bak_* tables until the data owner signs off.

-- ---------------------------------------------------------------------
-- Undo (after a COMMIT): put the saved codes back
-- ---------------------------------------------------------------------
-- UPDATE Category c JOIN zz_wi0020_bak_category k ON k.sCategrCd = c.sCategrCd
--    SET c.sIndstCdx = k.sIndstCdx, c.sModified = k.sModified, c.dModified = k.dModified;
-- UPDATE xxxSysMenuOthers o
--   JOIN zz_wi0020_bak_menuothers k
--     ON k.sMenuCDxx = o.sMenuCDxx AND k.sCategrCd = o.sCategrCd AND k.sObjectNm = o.sObjectNm
--   JOIN tmp_industry_fix m ON m.sCategrCd = k.sCategrCd AND o.sIndstCdx = m.sNewIndst
--    SET o.sIndstCdx = k.sIndstCdx;
-- (Recreate tmp_industry_fix from step 2 first.)
-- DROP TABLE zz_wi0020_bak_category, zz_wi0020_bak_menuothers;
