package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.po.controller.TestKit.err;
import static ph.com.guanzongroup.cas.po.controller.TestKit.ok;

import java.util.Arrays;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Master;
import ph.com.guanzongroup.cas.po.status.POCancellationStatus;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;

/**
 * WI-0024 slice 1 (rules sections 6 and 7, F4 and F5): which POs a PO
 * cancellation closes on confirm and puts back on cancel.
 */
public class POCancellationPOStatusTest {

    private POCancellation cancellation;
    private POCancellationBalance balance;
    private PurchaseOrder po;

    @Before
    public void setUp() throws Exception {
        cancellation = mock(POCancellation.class, CALLS_REAL_METHODS);
        balance = mock(POCancellationBalance.class);
        po = mock(PurchaseOrder.class, Answers.RETURNS_DEEP_STUBS);
        Model_PO_Cancellation_Master loMaster = mock(Model_PO_Cancellation_Master.class);
        when(loMaster.getTransactionNo()).thenReturn("C001");
        doReturn(loMaster).when(cancellation).getMaster();
        doReturn(balance).when(cancellation).balance();
        doReturn(Arrays.asList(
                new POCancellationBalance.Line("P001", "S1", 2),
                new POCancellationBalance.Line("P001", "S2", 1)))
                .when(cancellation).balanceLines();
        doReturn(po).when(cancellation).openPurchaseOrder("P001");
        when(po.Master().getTransactionStatus()).thenReturn(PurchaseOrderStatus.APPROVED);
        when(po.POCancelTransaction(anyString())).thenReturn(ok());
        when(po.RevertStatus()).thenReturn(ok());
    }

    @Test
    public void confirmClosesAFullyCancelledPOWithRemarksNamingTheCancellation() throws Exception {
        when(balance.isFullyCancelled("P001")).thenReturn(true);
        assertEquals("success", cancellation.updatePurchaseOrder(POCancellationStatus.CONFIRMED).get("result"));
        verify(po).POCancelTransaction("Fully cancelled by PO cancellation C001.");
    }

    @Test
    public void confirmLeavesAPOWithOpenOrReceivedLinesAlone() throws Exception {
        when(balance.isFullyCancelled("P001")).thenReturn(false);
        assertEquals("success", cancellation.updatePurchaseOrder(POCancellationStatus.CONFIRMED).get("result"));
        verify(cancellation, never()).openPurchaseOrder(anyString());
    }

    @Test
    public void confirmDoesNotCancelAPOTwice() throws Exception {
        when(balance.isFullyCancelled("P001")).thenReturn(true);
        when(po.Master().getTransactionStatus()).thenReturn(PurchaseOrderStatus.CANCELLED);
        assertEquals("success", cancellation.updatePurchaseOrder(POCancellationStatus.CONFIRMED).get("result"));
        verify(po, never()).POCancelTransaction(anyString());
    }

    @Test
    public void confirmReportsAPOStatusError() throws Exception {
        when(balance.isFullyCancelled("P001")).thenReturn(true);
        when(po.POCancelTransaction(anyString())).thenReturn(err("Write failed"));
        JSONObject loJSON = cancellation.updatePurchaseOrder(POCancellationStatus.CONFIRMED);
        assertEquals("Write failed", loJSON.get("message"));
    }

    @Test
    public void cancelPutsBackAPOThisCancellationClosed() throws Exception {
        when(balance.wasClosedBy("P001", "C001")).thenReturn(true);
        assertEquals("success", cancellation.updatePurchaseOrder(POCancellationStatus.CANCELLED).get("result"));
        verify(po).RevertStatus();
    }

    @Test
    public void cancelLeavesAnyOtherPOAlone() throws Exception {
        //F5: an approved PO used to be put back to its previous status too
        when(balance.wasClosedBy("P001", "C001")).thenReturn(false);
        assertEquals("success", cancellation.updatePurchaseOrder(POCancellationStatus.CANCELLED).get("result"));
        verify(cancellation, never()).openPurchaseOrder(anyString());
        verify(po, never()).RevertStatus();
    }

    @Test
    public void eachPOIsCheckedOnce() throws Exception {
        when(balance.isFullyCancelled("P001")).thenReturn(false);
        cancellation.updatePurchaseOrder(POCancellationStatus.CONFIRMED);
        verify(balance).isFullyCancelled("P001");
    }
}
