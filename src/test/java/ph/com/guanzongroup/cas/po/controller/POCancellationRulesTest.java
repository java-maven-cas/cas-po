package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.po.controller.TestKit.row;
import static ph.com.guanzongroup.cas.po.controller.TestKit.rows;

import java.lang.reflect.Field;
import java.util.Arrays;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Master;
import ph.com.guanzongroup.cas.po.status.POCancellationStatus;

/**
 * WI-0024 slice 2 (rules sections 3 to 5 and 7; decisions 2, 5, 7; F6):
 * the checks at confirm, the reason to cancel, Void final, the header from
 * the PO and the eligible PO statuses.
 */
public class POCancellationRulesTest {

    private POCancellation cancellation;
    private POCancellationBalance balance;
    private Model_PO_Cancellation_Master master;

    @Before
    public void setUp() throws Exception {
        cancellation = mock(POCancellation.class, CALLS_REAL_METHODS);
        balance = mock(POCancellationBalance.class);
        master = mock(Model_PO_Cancellation_Master.class);
        when(master.getRemarks()).thenReturn("Supplier is out of stock");
        when(master.getSourceNo()).thenReturn("P001");
        doReturn(master).when(cancellation).getMaster();
        doReturn(balance).when(cancellation).balance();
        doReturn(Arrays.asList(
                new POCancellationBalance.Line("P001", "S1", 2),
                new POCancellationBalance.Line("", "", 0)))
                .when(cancellation).balanceLines();
        when(balance.orderStatus("P001")).thenReturn("5");
    }

    private static void assertError(JSONObject foJSON, String fsMessage) {
        assertEquals(String.valueOf(foJSON), "error", foJSON.get("result"));
        assertEquals(fsMessage, foJSON.get("message"));
    }

    // ---------------------------------------------------------------- confirm checks

    @Test
    public void confirmNeedsAReason() throws Exception {
        when(master.getRemarks()).thenReturn("  ");
        assertError(cancellation.checkConfirm(),
                "Please enter the reason for the cancellation in the remarks and save it before confirming.");
        when(master.getRemarks()).thenReturn(null);
        assertEquals("error", cancellation.checkConfirm().get("result"));
    }

    @Test
    public void confirmNeedsThePO() throws Exception {
        when(master.getSourceNo()).thenReturn("");
        assertError(cancellation.checkConfirm(), "Purchase order is not set.");
    }

    @Test
    public void confirmRefusesALineFromAnotherPO() throws Exception {
        doReturn(Arrays.asList(
                new POCancellationBalance.Line("P001", "S1", 2),
                new POCancellationBalance.Line("P002", "S2", 1)))
                .when(cancellation).balanceLines();
        assertError(cancellation.checkConfirm(), "A cancellation covers one PO: item S2 is from PO P002, not P001.");
    }

    @Test
    public void confirmAcceptsAnApprovedPostedOrPaidPO() throws Exception {
        for (String lsStatus : new String[]{"5", "6", "7"}) {
            when(balance.orderStatus("P001")).thenReturn(lsStatus);
            assertEquals(lsStatus, "success", cancellation.checkConfirm().get("result"));
        }
    }

    @Test
    public void confirmRefusesAPOThatIsNoLongerEligible() throws Exception {
        when(balance.orderStatus("P001")).thenReturn("2");
        assertError(cancellation.checkConfirm(),
                "PO P001 can no longer be cancelled: it is Processed. Only an approved, posted or paid PO can.");
        when(balance.orderStatus("P001")).thenReturn("3");
        assertError(cancellation.checkConfirm(),
                "PO P001 can no longer be cancelled: it is Cancelled. Only an approved, posted or paid PO can.");
    }

    @Test
    public void confirmRefusesAPOThatIsNotFound() throws Exception {
        when(balance.orderStatus("P001")).thenReturn(null);
        assertError(cancellation.checkConfirm(), "PO P001 is not found.");
    }

    // ---------------------------------------------------------------- cancel reason

    @Test
    public void cancellingNeedsAReason() throws Exception {
        assertError(cancellation.CancelTransaction(), "Please enter the reason for the cancellation.");
        assertError(cancellation.CancelTransaction(" "), "Please enter the reason for the cancellation.");
        verify(cancellation, never()).balance();
    }

    @Test
    public void theReasonFitsTheHistoryRemarks() {
        assertEquals("Wrong supplier", POCancellation.historyRemarks("  Wrong supplier "));
        StringBuilder loLong = new StringBuilder();
        for (int lnCtr = 0; lnCtr < 200; lnCtr++) {
            loLong.append('x');
        }
        assertEquals(128, POCancellation.historyRemarks(loLong.toString()).length());
    }

    // ---------------------------------------------------------------- void final (F6)

    @Test
    public void aVoidedCancellationCannotBeUpdated() throws Exception {
        Model_PO_Cancellation_Master loMaster = mock(Model_PO_Cancellation_Master.class);
        when(loMaster.getValue("cTranStat")).thenReturn(POCancellationStatus.VOID);
        setField(cancellation, "poMaster", loMaster);
        assertError(cancellation.UpdateTransaction(), "Transaction was already voided.");
    }

    // ---------------------------------------------------------------- header from the PO

    @Test
    public void theHeaderComesFromThePO() {
        cancellation.copyHeader("C01", "0009", "09");
        verify(master).setCompanyID("C01");
        verify(master).setCategory("0009");
        verify(master).setIndustryId("09");
    }

    @Test
    public void aBlankPOValueKeepsTheCurrentOne() {
        cancellation.copyHeader("", null, " ");
        verify(master, never()).setCompanyID(anyString());
        verify(master, never()).setCategory(anyString());
        verify(master, never()).setIndustryId(anyString());
    }

    // ---------------------------------------------------------------- eligible POs (decision 2)

    @Test
    public void eligiblePOsAreApprovedPostedOrPaid() {
        for (String lsStatus : new String[]{"5", "6", "7"}) {
            assertTrue(lsStatus, POCancellationBalance.isEligible(lsStatus));
        }
        for (String lsStatus : new String[]{"0", "1", "2", "3", "4", "9", "E", null}) {
            assertFalse(String.valueOf(lsStatus), POCancellationBalance.isEligible(lsStatus));
        }
        assertEquals("a.cTranStat IN ('5', '6', '7')", POCancellationBalance.eligibleCondition("a.cTranStat"));
    }

    @Test
    public void thePOLookupShowsOnlyTheUsersBranch() {
        //O5, owner 2026-12-22: "own branch only"
        assertEquals("a.sBranchCd = 'GCC3'", POCancellationBalance.ownBranchCondition("a.sBranchCd", "GCC3"));
    }

    @Test
    public void thePOStatusIsReadNow() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        POCancellationBalance loBalance = new POCancellationBalance(loGRider, "M001");
        when(loGRider.executeQuery(anyString())).thenReturn(rows(row("cTranStat", "6")));
        assertEquals("6", loBalance.orderStatus("P001"));
        when(loGRider.executeQuery(anyString())).thenReturn(rows());
        assertNull(loBalance.orderStatus("P001"));
    }

    @Test
    public void statusNamesForMessages() {
        assertEquals("Processed", POCancellationBalance.statusName("2"));
        assertEquals("Paid", POCancellationBalance.statusName("7"));
        assertEquals("E", POCancellationBalance.statusName("E"));
    }

    private static void setField(Object foTarget, String fsName, Object foValue) throws Exception {
        Class<?> loClass = foTarget.getClass();
        while (loClass != null) {
            try {
                Field loField = loClass.getDeclaredField(fsName);
                loField.setAccessible(true);
                loField.set(foTarget, foValue);
                return;
            } catch (NoSuchFieldException ex) {
                loClass = loClass.getSuperclass();
            }
        }
        throw new NoSuchFieldException(fsName);
    }
}
