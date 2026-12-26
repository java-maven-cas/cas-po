package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import ph.com.guanzongroup.cas.fund.controller.Payee;
import ph.com.guanzongroup.cas.fund.services.FundControllers;
import ph.com.guanzongroup.cas.po.hook.PaymentRequestWriter;
import ph.com.guanzongroup.cas.po.model.Model_PO_Master;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;

/** The advance payment request goes through the registered PaymentRequestWriter with the PO's values. */
public class AdvancePaymentWriterTest {

    private GRiderCAS app;
    private PurchaseOrder po;
    private Model_PO_Master master;
    private FundControllers fund;
    private final Date date = new Date();

    @Before
    @SuppressWarnings("unchecked")
    public void po() throws Exception {
        app = mock(GRiderCAS.class);
        when(app.isMainOffice()).thenReturn(true);
        when(app.getDepartment()).thenReturn("D01");
        master = mock(Model_PO_Master.class);
        when(master.getWithAdvPaym()).thenReturn(true);
        when(master.getNetTotal()).thenReturn(1000.0);
        when(master.getDownPaymentRatesPercentage()).thenReturn(10.0);
        when(master.getDownPaymentRatesAmount()).thenReturn(50.0);
        when(master.getTransactionDate()).thenReturn(date);
        when(master.getDestinationID()).thenReturn("M001");
        when(master.getRemarks()).thenReturn("for stocks");
        when(master.getIndustryID()).thenReturn("05");
        when(master.getCompanyID()).thenReturn("C01");
        when(master.getTransactionNo()).thenReturn("PO0001");
        when(master.getSupplierID()).thenReturn("S001");
        po = mock(PurchaseOrder.class);
        when(po.Master()).thenReturn(master);
        when(po.getSourceCode()).thenReturn("PO");

        Payee loPayee = mock(Payee.class);
        JSONObject loFound = new JSONObject();
        loFound.put("result", "success");
        loFound.put("sPayeeIDx", "P001");
        when(loPayee.searchPayee("S001")).thenReturn(loFound);
        fund = mock(FundControllers.class);
        when(fund.Payee()).thenReturn(loPayee);
    }

    @Test
    public void theWriterGetsThePOsValuesAndSavesLater() throws Exception {
        AtomicReference<PaymentRequestWriter.AdvancePayment> loSeen = new AtomicReference<>();
        AtomicInteger loSaves = new AtomicInteger();
        PaymentRequestWriter loWriter = (foApp, foPayment) -> {
            assertSame(app, foApp);
            loSeen.set(foPayment);
            return () -> {
                loSaves.incrementAndGet();
                JSONObject loJSON = new JSONObject();
                loJSON.put("result", "success");
                return loJSON;
            };
        };
        PurchaseOrderAdvancePayment loAdvance = new PurchaseOrderAdvancePayment(po, app, () -> fund, () -> loWriter);

        assertEquals("success", loAdvance.prepare().get("result"));
        assertEquals(0, loSaves.get());
        PaymentRequestWriter.AdvancePayment loPayment = loSeen.get();
        assertEquals(150.0, loPayment.getAmount(), 0.00001); //1000 x 10% + 50
        assertEquals(date, loPayment.getTransactionDate());
        assertEquals("M001", loPayment.getBranchCode());
        assertEquals("D01", loPayment.getDepartmentId());
        assertEquals("for stocks", loPayment.getRemarks());
        assertEquals("05", loPayment.getIndustryId());
        assertEquals("C01", loPayment.getCompanyId());
        assertEquals("PO", loPayment.getSourceCode());
        assertEquals("PO0001", loPayment.getOrderNo());
        assertEquals("P001", loPayment.getPayeeId());
        assertEquals(PurchaseOrderStatus.CONFIRMED, loPayment.getStatus());

        assertEquals("success", loAdvance.save().get("result"));
        assertEquals(1, loSaves.get());
    }

    @Test
    public void noDepartmentOutsideTheMainOfficeAndWarehouse() throws Exception {
        when(app.isMainOffice()).thenReturn(false);
        AtomicReference<PaymentRequestWriter.AdvancePayment> loSeen = new AtomicReference<>();
        new PurchaseOrderAdvancePayment(po, app, () -> fund, () -> (foApp, foPayment) -> {
            loSeen.set(foPayment);
            return () -> null;
        }).prepare();
        assertNull(loSeen.get().getDepartmentId());
    }

    @Test
    public void withoutAWriterTheApprovalStops() {
        JSONObject loJSON = new PurchaseOrderAdvancePayment(po, app, () -> fund, () -> null).prepare();
        assertEquals("error", loJSON.get("result"));
        assertTrue(((String) loJSON.get("message")).contains("no payment request writer"));
    }

    @Test
    public void aSaveErrorIsReturnedAndNoResultIsAnError() throws Exception {
        JSONObject loError = new JSONObject();
        loError.put("result", "error");
        loError.put("message", "PRF series taken");
        PurchaseOrderAdvancePayment loAdvance = new PurchaseOrderAdvancePayment(po, app, () -> fund,
                () -> (foApp, foPayment) -> () -> loError);
        loAdvance.prepare();
        assertSame(loError, loAdvance.save());

        loAdvance = new PurchaseOrderAdvancePayment(po, app, () -> fund, () -> (foApp, foPayment) -> () -> null);
        loAdvance.prepare();
        assertEquals("error", loAdvance.save().get("result"));
    }

    @Test
    public void nothingToWriteWithoutAnAdvance() {
        when(master.getWithAdvPaym()).thenReturn(false);
        assertEquals("success", new PurchaseOrderAdvancePayment(po, app, () -> fund, () -> null).prepare().get("result"));
    }
}
