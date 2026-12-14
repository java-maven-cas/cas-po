-- =====================================================================
-- WI-0020 deploy step 05: PO_Detail.sAddlInfo (bundle / promo information)
-- Type: SCHEMA CHANGE (adds one nullable column; nothing is removed)
-- Status: NOT RUN. Test DB: run only on the owner's request.
--         Production: the owner said on 2026-12-11 that the DB change is
--         approved ("Build MP, DB is approved"); record the approval
--         reference (name / role / date) in DEPLOY-LOG.md before running.
-- Needs: nothing. Afterwards: the metadata file (see the end).
--
-- Rule: PO-BR-030 / PO-FR-023 / PO-SF-016 (Final Rules workbook): an
-- optional per-line text that tags a line as a product bundle or promo;
-- printed when filled; it does not change the item master. Mobile Phone.
-- Column as proposed on the workbook's DDL sheet (PO-ISS-08 / PO-ISS-10):
-- varchar(256), NULL, no default, after sDescript.
--
-- Safe to re-run: it adds the column only when it is missing.
-- Existing rows get NULL (no bundle / promo information), so existing POs
-- and every other industry are unchanged.
-- =====================================================================

-- Before: expect 0 (column missing)
SELECT COUNT(*) AS nHasColumn
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PO_Detail' AND COLUMN_NAME = 'sAddlInfo';

SET @lsSQL = (SELECT IF(COUNT(*) = 0,
        'ALTER TABLE PO_Detail ADD COLUMN sAddlInfo varchar(256) DEFAULT NULL COMMENT ''Bundle / promo information (PO-BR-030)'' AFTER sDescript',
        'SELECT ''sAddlInfo already exists'' AS sNote')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PO_Detail' AND COLUMN_NAME = 'sAddlInfo');
PREPARE loStmt FROM @lsSQL;
EXECUTE loStmt;
DEALLOCATE PREPARE loStmt;

-- After: expect one row: sAddlInfo varchar(256) YES NULL, right after sDescript
SELECT ORDINAL_POSITION, COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PO_Detail'
  AND COLUMN_NAME IN ('sDescript', 'sAddlInfo', 'nOldPrice')
ORDER BY ORDINAL_POSITION;

-- ---------------------------------------------------------------------
-- Then, on EVERY workstation that uses this database:
-- copy deploy/metadata/Model_PO_Detail.xml over
-- <config>/metadata/new/Model_PO_Detail.xml (compare first: the shipped
-- file is the test DB's PO_Detail plus sAddlInfo after sDescript).
-- Order matters: database first, then the metadata file. A workstation
-- whose metadata file has no sAddlInfo keeps working and simply does not
-- show the bundle / promo field (cas-po checks the metadata).
-- ---------------------------------------------------------------------

-- ---------------------------------------------------------------------
-- Undo: put the old metadata file back on every workstation FIRST, then:
-- (drops the information typed in this column; export it first if any)
-- ---------------------------------------------------------------------
-- SELECT sTransNox, nEntryNox, sAddlInfo FROM PO_Detail WHERE sAddlInfo IS NOT NULL;
-- ALTER TABLE PO_Detail DROP COLUMN sAddlInfo;
