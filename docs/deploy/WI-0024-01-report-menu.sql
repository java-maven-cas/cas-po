-- WI-0024 step 01: Others > Reports > PO Cancellation (the PO cancellation reports)
-- Request : owner (Michael Cuison, Lead Developer), 2026-12-22, in chat
--           ("Start slice 4"; rules file section 8, PC-BR-031, PC-FR-019:
--           "Under Others > Reports, as the quotation reports").
-- Purpose : a new menu item 2500000303 "PO Cancellation" in the Reports
--           group (2500000211) of the Others module, placed for the same
--           industry / category pairs as the request report (menu 2500000210),
--           as the supplier quotation report (WI-0023-01) was: its rows are
--           copied with the new screen's form and object names. cas-app opens
--           the screen by the object name
--           ph.com.guanzongroup.integsys.views.POCancellationReportController
--           (cas-po PurchaseOrderScreens). The form name is for integsys only;
--           integsys has no such screen.
-- Needs   : cas-poqt WI-0022-06-report-menu.sql run first (the request report
--           rows and the Others module for the other industries).
-- Status  : RUN on the test DB (gcasys_dbf) 2026-12-22 (owner: "Yes, run it"): 1 menu row,
--           17 placement rows. NOT run on staging or production. See docs/DEPLOY-LOG.md.
-- Additive only: inserts new rows; fails on a duplicate key instead of overwriting.

-- Check before running (expect 0, 0 and 17 on the test DB; the last is the
-- number of request report rows, which is what this copies):
-- SELECT COUNT(*) FROM xxxSysMenu WHERE sMenuCDxx = '2500000303';
-- SELECT COUNT(*) FROM xxxSysMenuOthers WHERE sMenuCDxx = '2500000303';
-- SELECT COUNT(*) FROM xxxSysMenuOthers WHERE sMenuCDxx = '2500000210' AND cRecdStat = '1';

INSERT INTO xxxSysMenu
    (sMenuCDxx, sProdctID, sSysMdlCD, nMnuOrder, sMenuName, sMenuDesc, sRemarksx,
     sMenuGrpx, nUserRght, dCreatedx, cRecdStat, sModified, dModified)
VALUES
    ('2500000303', 'CAS', 'OTH', 8, 'PO Cancellation', 'PO Cancellation - Reports',
     'WI-0024: register, cancelled lines, summaries by PO, supplier, branch, industry, category',
     '2500000211', 255, CURDATE(), '1', 'WI0024-01', NOW());

INSERT INTO xxxSysMenuOthers
    (sMenuCDxx, sIndstCdx, sCategrCd, sCmdTypex, sCommandx, sFormName, sObjectNm,
     nUserRght, dCreatedx, cRecdStat, sModified, dModified)
SELECT '2500000303', m.sIndstCdx, m.sCategrCd, m.sCmdTypex, m.sCommandx,
       '/ph/com/guanzongroup/integsys/views/POCancellationReport.fxml',
       'ph.com.guanzongroup.integsys.views.POCancellationReportController',
       m.nUserRght, CURDATE(), '1', 'WI0024-01', NOW()
  FROM xxxSysMenuOthers m
 WHERE m.sMenuCDxx = '2500000210'
   AND m.cRecdStat = '1';

-- Check after running (expect 1 and the same number as the request report rows):
-- SELECT COUNT(*) FROM xxxSysMenu WHERE sModified = 'WI0024-01';
-- SELECT COUNT(*) FROM xxxSysMenuOthers WHERE sModified = 'WI0024-01';

-- Backout:
-- DELETE FROM xxxSysMenuOthers WHERE sMenuCDxx = '2500000303' AND sModified = 'WI0024-01';
-- DELETE FROM xxxSysMenu WHERE sMenuCDxx = '2500000303' AND sModified = 'WI0024-01';