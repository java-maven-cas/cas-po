package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.po.controller.TestKit.row;
import static ph.com.guanzongroup.cas.po.controller.TestKit.rows;

import java.sql.Date;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Map;
import net.sf.jasperreports.engine.JasperPrint;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;

/** WI-0024 slice 4 (PC-BR-030, PC-FR-018): the PO cancellation printout. */
public class POCancellationPrintTest {

    private static final String ENCRYPTED = "0123456789ABCDEF0123456789ABCDEF";

    private static Map<String, Object> master(String fsStatus, String fsEntryBy) {
        return row("sTransNox", "C1", "dTransact", Date.valueOf("2026-11-20"), "sSourceNo", "PO1",
                "sRemarksx", "Supplier out of stock", "cTranStat", fsStatus, "nTranTotl", 1100.0,
                "sEntryByx", fsEntryBy, "dEntryDte", Timestamp.valueOf("2026-11-20 14:05:00"),
                "xSupplier", "Acme Trading", "xBranchNm", "Main", "xIndustry", "Motorcycle", "xCategory", "MC Spareparts",
                "xCompany", "Guanzon Merchandising");
    }

    private static GRiderCAS driver(Map<String, Object> foMaster) throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        when(loGRider.executeQuery(POCancellationPrint.masterSQL("C1"))).thenReturn(rows(foMaster));
        when(loGRider.executeQuery(POCancellationPrint.linesSQL("C1"))).thenReturn(rows(
                row("nEntryNox", 1, "sOrderNox", "PO1", "sStockIDx", "ST01", "nQuantity", 10.0, "nUnitPrce", 100.0,
                        "xBarCodex", "OF-01", "xDescript", "Oil filter"),
                row("nEntryNox", 2, "sOrderNox", "PO1", "sStockIDx", "ST02", "nQuantity", 2.0, "nUnitPrce", 50.0,
                        "xBarCodex", "SP-02", "xDescript", "Spark plug")));
        when(loGRider.Decrypt(ENCRYPTED)).thenReturn("M001111001");
        when(loGRider.executeQuery(POCancellationReportLayout.userSQL("M001111001"))).thenReturn(rows(row("sCompnyNm", "Ana Encoder")));
        when(loGRider.executeQuery(POCancellationReportLayout.userSQL("M001222002"))).thenReturn(rows(row("sCompnyNm", "Ben Supervisor")));
        return loGRider;
    }

    @Test
    public void aConfirmedCancellationPrintsBothSignatories() throws Exception {
        GRiderCAS loGRider = driver(master("1", ENCRYPTED));
        when(loGRider.executeQuery(POCancellationPrint.historySQL("C1", "1"))).thenReturn(rows(
                row("sModified", "M001222002", "dModified", Timestamp.valueOf("2026-11-21 09:30:00"))));

        POCancellationPrint loPrint = POCancellationPrint.load(loGRider, "C1");
        assertEquals("PO1", loPrint.getHeader("sOrderNo"));
        assertEquals("Acme Trading", loPrint.getHeader("sSupplier"));
        assertEquals("Confirmed", loPrint.getHeader("sStatus"));
        assertEquals("11/20/2026", loPrint.getHeader("sTransact"));
        assertEquals("Supplier out of stock", loPrint.getHeader("sRemarks"));
        assertEquals(1100.0, (Double) loPrint.getHeader("nTranTotl"), 0); //as saved, not recomputed

        assertEquals(2, loPrint.getLines().size());
        assertEquals("OF-01", loPrint.getLines().get(0).getBarcode());
        assertEquals(1000, loPrint.getLines().get(0).getAmount(), 0.0001);
        assertEquals(100, loPrint.getLines().get(1).getAmount(), 0.0001);

        assertEquals("Ana Encoder", loPrint.getEncoder().getName());
        assertEquals("11/20/2026 02:05 PM", loPrint.getEncoder().getWhen());
        assertEquals("Ben Supervisor", loPrint.getConfirmer().getName());
        assertEquals("11/21/2026 09:30 AM", loPrint.getConfirmer().getWhen());

        JasperPrint loReport = loPrint.fill();
        assertTrue(loReport.getPages().size() >= 1);
    }

    @Test
    public void anOpenCancellationPrintsNoConfirmer() throws Exception {
        GRiderCAS loGRider = driver(master("0", "M001111001"));
        POCancellationPrint loPrint = POCancellationPrint.load(loGRider, "C1");
        assertEquals("Open", loPrint.getHeader("sStatus"));
        assertEquals("Ana Encoder", loPrint.getEncoder().getName()); //a plain user ID is not decrypted
        assertEquals("", loPrint.getConfirmer().getName());
        assertEquals("", loPrint.getConfirmer().getWhen());
        verify(loGRider, never()).executeQuery(contains("Transaction_Status_History"));
        loPrint.fill();
    }

    @Test
    public void aReversedCancellationStillShowsWhoConfirmedIt() throws Exception {
        GRiderCAS loGRider = driver(master("3", ""));
        when(loGRider.executeQuery(POCancellationPrint.historySQL("C1", "1"))).thenReturn(rows(
                row("sModified", "M001222002", "dModified", Timestamp.valueOf("2026-11-21 09:30:00"))));
        POCancellationPrint loPrint = POCancellationPrint.load(loGRider, "C1");
        assertEquals("Cancelled", loPrint.getHeader("sStatus"));
        assertEquals("", loPrint.getEncoder().getName());
        assertEquals("Ben Supervisor", loPrint.getConfirmer().getName());
    }

    @Test
    public void aMissingCancellationIsAnError() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        when(loGRider.executeQuery(POCancellationPrint.masterSQL("C9"))).thenReturn(rows());
        try {
            POCancellationPrint.load(loGRider, "C9");
            fail();
        } catch (SQLException ex) {
            assertEquals("PO cancellation C9 was not found.", ex.getMessage());
        }
    }

    @Test
    public void theConfirmerComesFromTheActiveConfirmOfThisCancellation() {
        String lsSQL = POCancellationPrint.historySQL("C1", "1");
        assertTrue(lsSQL, lsSQL.contains("sTableNme = 'PO_Cancellation_Master'"));
        assertTrue(lsSQL, lsSQL.contains("sSourceNo = 'C1'"));
        assertTrue(lsSQL, lsSQL.contains("cRefrStat = '1'"));
        assertTrue(lsSQL, lsSQL.contains("cTranStat = '1'"));
        assertTrue(lsSQL, lsSQL.contains("ORDER BY dModified DESC LIMIT 1"));
    }

    @Test
    public void statusNames() {
        assertEquals("Open", POCancellationPrint.statusName("0"));
        assertEquals("Confirmed", POCancellationPrint.statusName("1"));
        assertEquals("Cancelled", POCancellationPrint.statusName("3"));
        assertEquals("Void", POCancellationPrint.statusName("4"));
        assertEquals("9", POCancellationPrint.statusName("9"));
        assertEquals("", POCancellationPrint.statusName(null));
    }
}
