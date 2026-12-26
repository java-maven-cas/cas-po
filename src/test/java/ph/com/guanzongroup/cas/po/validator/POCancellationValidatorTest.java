package ph.com.guanzongroup.cas.po.validator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static ph.com.guanzongroup.cas.po.validator.PurchaseOrderTestData.TODAY;
import static ph.com.guanzongroup.cas.po.validator.PurchaseOrderTestData.date;
import static ph.com.guanzongroup.cas.po.validator.PurchaseOrderTestData.driver;

import java.util.ArrayList;
import java.util.Arrays;
import ph.com.guanzongroup.appdriver.iface.GValidator;
import org.json.simple.JSONObject;
import org.junit.Test;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Detail;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Master;
import ph.com.guanzongroup.cas.po.status.POCancellationStatus;

/**
 * PO Cancellation rules (POCancellationValidator, POCancellation_General and
 * the factory), as moved from cas-purchasing.
 */
public class POCancellationValidatorTest {

    private static Model_PO_Cancellation_Master master(String fsStatus, String fsIndustry, String fsSourceNo) {
        Model_PO_Cancellation_Master loMaster = mock(Model_PO_Cancellation_Master.class);
        doReturn(fsStatus).when(loMaster).getTransactionStatus();
        doReturn(fsIndustry).when(loMaster).getIndustryId();
        doReturn(fsSourceNo).when(loMaster).getSourceNo();
        doReturn(date(TODAY)).when(loMaster).getTransactionDate();
        return loMaster;
    }

    private static Model_PO_Cancellation_Detail detail(String fsStockId, double fnQuantity) {
        Model_PO_Cancellation_Detail loDetail = mock(Model_PO_Cancellation_Detail.class);
        doReturn(fsStockId).when(loDetail).getStockId();
        doReturn(fnQuantity).when(loDetail).getQuantity();
        return loDetail;
    }

    private static JSONObject validateNew(GValidator foValidator, Model_PO_Cancellation_Master foMaster,
            Model_PO_Cancellation_Detail... faDetails) {
        foValidator.setApplicationDriver(driver("D001"));
        foValidator.setTransactionStatus(POCancellationStatus.OPEN);
        foValidator.setMaster(foMaster);
        foValidator.setDetail(new ArrayList<Object>(Arrays.asList((Object[]) faDetails)));
        return foValidator.validate();
    }

    private static void assertError(JSONObject foJSON, String fsMessagePart) {
        assertEquals(String.valueOf(foJSON), "error", foJSON.get("result"));
        assertTrue(String.valueOf(foJSON.get("message")), String.valueOf(foJSON.get("message")).contains(fsMessagePart));
    }

    // ---------------------------------------------------------------- factory

    @Test
    public void factory_generalIndustriesUseGeneral() {
        for (String lsIndustry : new String[]{"07", "08", "09", "10"}) {
            assertEquals(lsIndustry, POCancellation_General.class, POCancellationValidatorFactory.make(lsIndustry).getClass());
        }
    }

    @Test
    public void factory_otherIndustriesUseTheSharedRules() {
        for (String lsIndustry : new String[]{"00", "01", "02", "03", "04", "05", "06", "11"}) {
            assertEquals(lsIndustry, POCancellationValidator.class, POCancellationValidatorFactory.make(lsIndustry).getClass());
        }
    }

    @Test
    public void factory_unknownIndustryFallsBackToGeneral() {
        //cas-purchasing returned null here
        assertEquals(POCancellation_General.class, POCancellationValidatorFactory.make("99").getClass());
    }

    // ---------------------------------------------------------------- new (OPEN)

    @Test
    public void new_validWithIndustry() {
        JSONObject loJSON = validateNew(new POCancellationValidator(),
                master(POCancellationStatus.OPEN, "01", "M001PO000001"), detail("STK001", 2));
        assertEquals(String.valueOf(loJSON), "success", loJSON.get("result"));
    }

    @Test
    public void new_industryRequiredOutsideGeneral() {
        assertError(validateNew(new POCancellationValidator(),
                master(POCancellationStatus.OPEN, "", "M001PO000001"), detail("STK001", 2)), "Industry is not set");
        assertError(validateNew(new POCancellationValidator(),
                master(POCancellationStatus.OPEN, null, "M001PO000001"), detail("STK001", 2)), "Industry is not set");
    }

    @Test
    public void new_generalSkipsTheIndustryCheck() {
        JSONObject loJSON = validateNew(new POCancellation_General(),
                master(POCancellationStatus.OPEN, "", "M001PO000001"), detail("STK001", 2));
        assertEquals(String.valueOf(loJSON), "success", loJSON.get("result"));
    }

    @Test
    public void new_sourcePurchaseOrderRequired() {
        //WI-0024 (F6): the message said "Bank Account is not set."
        assertError(validateNew(new POCancellation_General(),
                master(POCancellationStatus.OPEN, "09", ""), detail("STK001", 2)), "Purchase order is not set");
    }

    @Test
    public void new_needsADetailWithQuantity() {
        assertError(validateNew(new POCancellation_General(),
                master(POCancellationStatus.OPEN, "09", "M001PO000001"), detail("STK001", 0), detail("", 3)), "Detail is not set");
    }

    // ---------------------------------------------------------------- status changes

    @Test
    public void status_confirmFromOpenOrReturnedOnly() {
        assertEquals("success", POCancellationValidator.validateStatusChange(POCancellationStatus.OPEN, POCancellationStatus.CONFIRMED).get("result"));
        assertEquals("success", POCancellationValidator.validateStatusChange("9", POCancellationStatus.CONFIRMED).get("result"));
        assertError(POCancellationValidator.validateStatusChange(POCancellationStatus.CONFIRMED, POCancellationStatus.CONFIRMED), "already confirmed");
        assertError(POCancellationValidator.validateStatusChange(POCancellationStatus.VOID, POCancellationStatus.CONFIRMED), "confirmation failed");
    }

    @Test
    public void status_voidFromOpenOnly() {
        assertEquals("success", POCancellationValidator.validateStatusChange(POCancellationStatus.OPEN, POCancellationStatus.VOID).get("result"));
        assertError(POCancellationValidator.validateStatusChange(POCancellationStatus.CONFIRMED, POCancellationStatus.VOID), "VOID failed");
    }

    @Test
    public void status_cancelFromConfirmedOnly() {
        assertEquals("success", POCancellationValidator.validateStatusChange(POCancellationStatus.CONFIRMED, POCancellationStatus.CANCELLED).get("result"));
        assertError(POCancellationValidator.validateStatusChange(POCancellationStatus.OPEN, POCancellationStatus.CANCELLED), "CANCELLATION failed");
    }

    @Test
    public void status_postingIsNotCheckedQuirk() {
        //kept from cas-purchasing: the rule uses the PO Quotation Request codes, where
        //POSTED is "5"; a cancellation posts with "2", so posting is never refused here
        assertEquals("success", POCancellationValidator.validateStatusChange(POCancellationStatus.OPEN, POCancellationStatus.POSTED).get("result"));
        assertEquals("success", POCancellationValidator.validateStatusChange(POCancellationStatus.POSTED, POCancellationStatus.POSTED).get("result"));
    }
}
