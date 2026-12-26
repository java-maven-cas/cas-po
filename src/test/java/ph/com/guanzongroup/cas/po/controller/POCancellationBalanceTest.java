package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.po.controller.TestKit.row;
import static ph.com.guanzongroup.cas.po.controller.TestKit.rows;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;

/**
 * WI-0024 slice 1: the PO side of a PO cancellation (POCancellationBalance).
 * Defects F1 to F5 of the rules file are covered here.
 */
public class POCancellationBalanceTest {

    private GRiderCAS gr;
    private POCancellationBalance balance;

    @Before
    public void setUp() throws Exception {
        gr = mock(GRiderCAS.class);
        when(gr.getServerDate()).thenReturn(Timestamp.valueOf("2026-12-22 10:00:00"));
        when(gr.executeQuery(anyString(), eq("PO_Detail"), anyString(), anyString(), anyString())).thenReturn(1L);
        balance = new POCancellationBalance(gr, "M001");
    }

    @SuppressWarnings("unchecked")
    private static ResultSet poLines(Map<String, Object>... faRows) {
        return rows(faRows);
    }

    private static Map<String, Object> poLine(int fnEntry, double fnQty, double fnReceived, double fnCancelled) {
        return row("nEntryNox", fnEntry, "nQuantity", fnQty, "nReceived", fnReceived, "nCancelld", fnCancelled,
                "xDescript", "Flare Nut");
    }

    private static List<POCancellationBalance.Line> line(double fnQty) {
        return Arrays.asList(new POCancellationBalance.Line("P001", "S001", fnQty));
    }

    private String updateSQL() throws Exception {
        ArgumentCaptor<String> loSQL = ArgumentCaptor.forClass(String.class);
        verify(gr).executeQuery(loSQL.capture(), eq("PO_Detail"), eq("M001"), eq(""), eq(""));
        return loSQL.getValue();
    }

    private void assertNoUpdate() throws Exception {
        verify(gr, never()).executeQuery(anyString(), eq("PO_Detail"), anyString(), anyString(), anyString());
    }

    private static void assertError(JSONObject foJSON, String fsMessage) {
        assertEquals(String.valueOf(foJSON), "error", foJSON.get("result"));
        assertEquals(fsMessage, foJSON.get("message"));
    }

    // ---------------------------------------------------------------- confirm (F1)

    @Test
    public void confirmAddsToWhatIsAlreadyCancelled() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(poLines(poLine(1, 10, 2, 3)));
        assertEquals("success", balance.add(line(4)).get("result"));
        String lsSQL = updateSQL();
        assertTrue(lsSQL, lsSQL.contains("nCancelld = nCancelld + (4.0)"));
        assertTrue(lsSQL, lsSQL.contains("WHERE sTransNox = 'P001' AND nEntryNox = 1"));
    }

    @Test
    public void confirmReadsThePOLineForUpdate() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(poLines(poLine(1, 10, 0, 0)));
        balance.add(line(1));
        ArgumentCaptor<String> loSQL = ArgumentCaptor.forClass(String.class);
        verify(gr).executeQuery(loSQL.capture());
        assertTrue(loSQL.getValue(), loSQL.getValue().endsWith("FOR UPDATE"));
        assertTrue(loSQL.getValue(), loSQL.getValue().contains("a.sStockIDx = 'S001'"));
    }

    @Test
    public void confirmRefusesMoreThanTheOutstandingQuantity() throws Exception {
        //ordered 10, received 2, cancelled 3: 5 outstanding
        when(gr.executeQuery(anyString())).thenReturn(poLines(poLine(1, 10, 2, 3)));
        assertError(balance.add(line(6)),
                "The quantity of Flare Nut to cancel (6) is more than what is still outstanding on PO P001 (5).");
        assertNoUpdate();
    }

    @Test
    public void confirmRefusesAnItemThatIsNotOnThePO() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(poLines());
        assertError(balance.add(line(1)),
                "The quantity of S001 to cancel (1) is more than what is still outstanding on PO P001 (0).");
        assertNoUpdate();
    }

    @Test
    public void confirmUsesTheFirstLineOfTheItemThatFits() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(poLines(poLine(1, 5, 4, 0), poLine(2, 5, 0, 0)));
        assertEquals("success", balance.add(line(3)).get("result"));
        assertTrue(updateSQL().contains("nEntryNox = 2"));
    }

    @Test
    public void confirmReportsAFailedUpdate() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(poLines(poLine(1, 10, 0, 0)));
        when(gr.executeQuery(anyString(), eq("PO_Detail"), anyString(), anyString(), anyString())).thenReturn(0L);
        assertError(balance.add(line(2)), "Unable to update the cancelled quantity of Flare Nut on PO P001.");
    }

    @Test
    public void emptyLinesAreSkipped() throws Exception {
        List<POCancellationBalance.Line> laLines = Arrays.asList(
                new POCancellationBalance.Line("", "S001", 1),
                new POCancellationBalance.Line("P001", null, 1),
                new POCancellationBalance.Line("P001", "S001", 0));
        assertEquals("success", balance.add(laLines).get("result"));
        verify(gr, never()).executeQuery(anyString());
        assertNoUpdate();
    }

    @Test(expected = SQLException.class)
    public void aFailedQueryIsAnError() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(null);
        balance.add(line(1));
    }

    // ---------------------------------------------------------------- cancel (F2, F3)

    @Test
    public void cancelGivesTheQuantityBack() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(poLines(poLine(1, 10, 2, 4)));
        assertEquals("success", balance.deduct(line(4)).get("result"));
        assertTrue(updateSQL().contains("nCancelld = nCancelld + (-4.0)"));
    }

    @Test
    public void cancelNeverMakesTheCancelledQuantityNegative() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(poLines(poLine(1, 10, 0, 2)));
        assertError(balance.deduct(line(4)), "Unable to give back 4 of Flare Nut to PO P001: only 2 is cancelled on it.");
        assertNoUpdate();
    }

    @Test
    public void cancelIsRefusedWhenTheLineWasReceivedPastWhatWouldBeLeft() throws Exception {
        //ordered 10, received 8, cancelled 4 (bad data): giving back 1 leaves 8 + 3 = 11 > 10
        when(gr.executeQuery(anyString())).thenReturn(poLines(poLine(1, 10, 8, 4)));
        assertError(balance.deduct(line(1)),
                "Unable to give back 1 of Flare Nut to PO P001: it was received since (ordered 10, received 8, cancelled 4).");
        assertNoUpdate();
    }

    // ---------------------------------------------------------------- PO closing (F4, F5)

    @Test
    public void aPOIsFullyCancelledOnlyWhenEveryLineIsCancelledAndNothingReceived() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(rows(row("nLines", 2, "nClosed", 2)));
        assertTrue(balance.isFullyCancelled("P001"));
        when(gr.executeQuery(anyString())).thenReturn(rows(row("nLines", 2, "nClosed", 1)));
        assertFalse(balance.isFullyCancelled("P001"));
        when(gr.executeQuery(anyString())).thenReturn(rows(row("nLines", 0, "nClosed", 0)));
        assertFalse(balance.isFullyCancelled("P001"));
    }

    @Test
    public void theClosingCheckCountsReceivedLinesAsOpen() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(rows(row("nLines", 1, "nClosed", 1)));
        balance.isFullyCancelled("P001");
        ArgumentCaptor<String> loSQL = ArgumentCaptor.forClass(String.class);
        verify(gr).executeQuery(loSQL.capture());
        assertTrue(loSQL.getValue(), loSQL.getValue().contains("nCancelld + 1.0E-5 >= nQuantity AND nReceived = 0"));
        assertTrue(loSQL.getValue(), loSQL.getValue().contains("WHERE sTransNox = 'P001'"));
    }

    @Test
    public void theReversalPutsBackOnlyAPOThisCancellationClosed() throws Exception {
        String lsMine = POCancellationBalance.closingRemarks("C001");
        when(gr.executeQuery(anyString())).thenReturn(rows(row("cTranStat", "3", "xRemarks", lsMine)));
        assertTrue(balance.wasClosedBy("P001", "C001"));
        //closed by another cancellation, or by hand
        when(gr.executeQuery(anyString())).thenReturn(rows(row("cTranStat", "3", "xRemarks", "CancelTransaction")));
        assertFalse(balance.wasClosedBy("P001", "C001"));
        //not cancelled (F5: an approved PO used to be reverted too)
        when(gr.executeQuery(anyString())).thenReturn(rows(row("cTranStat", "5", "xRemarks", lsMine)));
        assertFalse(balance.wasClosedBy("P001", "C001"));
        when(gr.executeQuery(anyString())).thenReturn(rows());
        assertFalse(balance.wasClosedBy("P001", "C001"));
    }

    @Test
    public void closingRemarksNameTheCancellation() {
        assertEquals("Fully cancelled by PO cancellation C001.", POCancellationBalance.closingRemarks("C001"));
    }

    @Test
    public void orderNosAreListedOnceInOrder() {
        List<String> laOrders = POCancellationBalance.orderNos(Arrays.asList(
                new POCancellationBalance.Line("P002", "S1", 1),
                new POCancellationBalance.Line("P001", "S2", 1),
                new POCancellationBalance.Line("P002", "S3", 1),
                new POCancellationBalance.Line("P003", "S4", 0)));
        assertEquals(Arrays.asList("P002", "P001"), laOrders);
    }

    @Test
    public void quantitiesShowWithoutTrailingZeros() {
        assertEquals("2", POCancellationBalance.plain(2.0));
        assertEquals("2.5", POCancellationBalance.plain(2.5));
    }
}
