package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.po.controller.TestKit.row;
import static ph.com.guanzongroup.cas.po.controller.TestKit.rows;

import java.sql.Date;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.sf.jasperreports.engine.JasperPrint;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.cas.po.controller.POCancellationReportLayout.Column;
import ph.com.guanzongroup.cas.po.controller.POCancellationReports.GroupBy;

/** WI-0024 slice 4 (PC-BR-031, PC-FR-019): the PO cancellation reports. */
public class POCancellationReportsTest {

    private static POCancellationReports.Filter filter() {
        return new POCancellationReports.Filter("2026-11-01", "2026-11-30");
    }

    @Test
    public void theRegisterHasEveryStatus() {
        String lsSQL = POCancellationReports.registerSQL(filter());
        assertTrue(lsSQL, lsSQL.contains("a.dTransact BETWEEN '2026-11-01' AND '2026-11-30'"));
        assertFalse(lsSQL, lsSQL.contains("cTranStat ="));
    }

    @Test
    public void linesAndSummariesAreConfirmedOnly() {
        assertTrue(POCancellationReports.linesSQL(filter()).contains("a.cTranStat = '1'"));
        for (GroupBy loGroup : GroupBy.values()) {
            String lsSQL = POCancellationReports.summarySQL(filter(), loGroup);
            assertTrue(lsSQL, lsSQL.contains("a.cTranStat = '1'"));
            assertTrue(lsSQL, lsSQL.contains("GROUP BY " + loGroup.column));
            assertTrue(lsSQL, lsSQL.contains("SUM(b.nQuantity * b.nUnitPrce)"));
        }
    }

    @Test
    public void aScopedScreenFiltersByExactCodes() {
        String lsSQL = POCancellationReports.registerSQL(filter().scope("01", "0000004", "M001").supplier("Acme"));
        assertTrue(lsSQL, lsSQL.contains("a.sIndstCdx = '01'"));
        assertTrue(lsSQL, lsSQL.contains("a.sCategrCd = '0000004'"));
        assertTrue(lsSQL, lsSQL.contains("a.sBranchCd = 'M001'"));
        assertTrue(lsSQL, lsSQL.contains("c.sCompnyNm LIKE '%Acme%'"));
    }

    @Test
    public void nameFiltersAndThePONumberContainTheText() {
        String lsSQL = POCancellationReports.linesSQL(filter().names("Moto", "", " Main ").orderNo("PO1"));
        assertTrue(lsSQL, lsSQL.contains("d.sDescript LIKE '%Moto%'"));
        assertTrue(lsSQL, lsSQL.contains("g.sBranchNm LIKE '%Main%'"));
        assertTrue(lsSQL, lsSQL.contains("a.sSourceNo LIKE '%PO1%'"));
        assertFalse(lsSQL, lsSQL.contains("j.sDescript LIKE"));
    }

    @Test
    public void theRegisterReadsEachCancellation() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        when(loGRider.executeQuery(POCancellationReports.registerSQL(filter()))).thenReturn(rows(
                row("sTransNox", "C1", "dTransact", Date.valueOf("2026-11-20"), "sSourceNo", "PO1", "nEntryNox", 2,
                        "nTranTotl", 1100.0, "cTranStat", "4", "sRemarksx", "Wrong PO", "xSupplier", "Acme",
                        "xIndustry", "Motorcycle", "xCategory", "MC Spareparts", "xBranchNm", "Main")));
        List<POCancellationReports.RegisterLine> laRows = POCancellationReports.register(loGRider, filter());
        assertEquals(1, laRows.size());
        assertEquals("11/20/2026", laRows.get(0).getTransactionDate());
        assertEquals("Void", laRows.get(0).getStatus());
        assertEquals(2, (int) laRows.get(0).getLines());
        JasperPrint loPrint = POCancellationReports.fillRegister("Guanzon", "Cancellations dated ...", laRows);
        assertEquals(1, loPrint.getPages().size());
    }

    @Test
    public void aLineAmountIsQuantityTimesThePOPrice() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        when(loGRider.executeQuery(POCancellationReports.linesSQL(filter()))).thenReturn(rows(
                row("sTransNox", "C1", "dTransact", Date.valueOf("2026-11-20"), "nEntryNox", 1, "sOrderNox", "PO1",
                        "nQuantity", 3.0, "nUnitPrce", 12.5, "xBarCodex", "OF-01", "xDescript", "Oil filter",
                        "xSupplier", "Acme", "xBranchNm", "Main")));
        List<POCancellationReports.CancelledLine> laRows = POCancellationReports.cancelledLines(loGRider, filter());
        assertEquals(37.5, laRows.get(0).getAmount(), 0.0001);
        POCancellationReports.fillCancelledLines("Guanzon", "", laRows);
    }

    @Test
    public void theSummaryEndsWithItsTotal() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        when(loGRider.executeQuery(POCancellationReports.summarySQL(filter(), GroupBy.SUPPLIER))).thenReturn(rows(
                row("xGroup", "Acme", "nCancels", 2, "nQuantity", 5.0, "nAmountxx", 500.0),
                row("xGroup", "Bolt Co", "nCancels", 1, "nQuantity", 1.5, "nAmountxx", 75.25)));
        List<POCancellationReports.SummaryLine> laRows = POCancellationReports.summary(loGRider, filter(), GroupBy.SUPPLIER);
        assertEquals(2, laRows.size());
        POCancellationReports.SummaryLine loTotal = POCancellationReports.total(laRows);
        assertEquals("Total", loTotal.getGroup());
        assertEquals(3, (int) loTotal.getCancellations());
        assertEquals(6.5, loTotal.getQuantity(), 0.0001);
        assertEquals(575.25, loTotal.getAmount(), 0.0001);
        POCancellationReports.fillSummary("Guanzon", "", GroupBy.SUPPLIER, laRows);
        assertEquals(2, laRows.size()); //the total is added to the report, not to the caller's list
    }

    @Test
    public void everyLayoutFitsTheLandscapePage() {
        List<Column[]> laLayouts = new ArrayList<>(Arrays.asList(POCancellationReports.REGISTER_COLUMNS,
                POCancellationReports.LINE_COLUMNS));
        for (GroupBy loGroup : GroupBy.values()) {
            laLayouts.add(POCancellationReports.summaryColumns(loGroup));
        }
        for (Column[] laColumns : laLayouts) {
            int lnWidth = 0;
            for (Column loColumn : laColumns) {
                lnWidth += loColumn.getWidth();
            }
            assertTrue(laColumns[0].getProperty() + " " + lnWidth, lnWidth <= 802);
        }
    }

    @Test
    public void noDateIsBlank() {
        assertEquals("", POCancellationReportLayout.date(null));
        assertEquals("", POCancellationReportLayout.date(Date.valueOf("1900-01-01")));
        assertEquals("01/02/2026", POCancellationReportLayout.date(Date.valueOf("2026-01-02")));
    }
}
