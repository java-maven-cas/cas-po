package ph.com.guanzongroup.cas.po.validator;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static ph.com.guanzongroup.cas.po.validator.FakeResultSet.row;
import static ph.com.guanzongroup.cas.po.validator.PurchaseOrderTestData.TODAY;
import static ph.com.guanzongroup.cas.po.validator.PurchaseOrderTestData.date;
import static ph.com.guanzongroup.cas.po.validator.PurchaseOrderTestData.driver;
import static ph.com.guanzongroup.cas.po.validator.PurchaseOrderTestData.line;
import static ph.com.guanzongroup.cas.po.validator.PurchaseOrderTestData.master;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;
import org.json.simple.JSONObject;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;
import ph.com.guanzongroup.cas.poqt.controller.QuotationOrders;

/**
 * WI-0023 slice 4 (SQ-BR-025, SQ-BR-026): a PO's quotation lines. Quotation
 * Q1 awarded 10 of ST01 and 4 of ST02 (a substitute for ST09); other POs
 * ordered 6 of ST01.
 */
public class PurchaseOrderQuotationLinesTest {

    private static final String POQT = PurchaseOrderStatus.SourceCode.POQUOTATION;

    /** Q1's awarded lines and what other POs ordered from it. */
    private static QuotationOrders q1Orders() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        doReturn(FakeResultSet.of(
                row("nEntryNox", 1, "sStockIDx", "ST01", "sDescript", "Helmet", "sReplacID", "", "sReplacDs", "", "nQuantity", 10.0),
                row("nEntryNox", 2, "sStockIDx", "ST09", "sDescript", "Gloves", "sReplacID", "ST02", "sReplacDs", "Gloves XL", "nQuantity", 4.0)))
                .when(loGRider).executeQuery(contains("FROM PO_Quotation_Detail"));
        doReturn(FakeResultSet.of(row("sStockIDx", "ST01", "nQuantity", 6.0)))
                .when(loGRider).executeQuery(contains("FROM PO_Master"));
        return QuotationOrders.load(loGRider, "Q1", "M001PO000001");
    }

    private static JSONObject check(String fsStatus, String fsQuotationStatus, LocalDate fdValidity,
            Model_PO_Detail... faLines) throws Exception {
        Map<String, Object> loHeader = row("cTranStat", fsQuotationStatus,
                "dValidity", new java.sql.Date(date(fdValidity).getTime()));
        PurchaseOrderValidator loValidator = new PurchaseOrderValidator() {
            @Override
            protected QuotationOrders loadQuotationOrders(String fsQuotationNo) {
                try {
                    return q1Orders();
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
            }
        };
        loValidator.setApplicationDriver(driver("D001", FakeResultSet.of(loHeader)));
        loValidator.setMaster(master().status(PurchaseOrderStatus.OPEN).build());
        loValidator.setDetail(new ArrayList<Object>(Arrays.asList((Object[]) faLines)));
        loValidator.setTransactionStatus(fsStatus);
        return loValidator.validateSourceLines();
    }

    private static String message(JSONObject foJSON) {
        return "success".equals(foJSON.get("result")) ? "success" : String.valueOf(foJSON.get("message"));
    }

    @Test
    public void ordersUpToWhatIsLeft() throws Exception {
        assertEquals("success", message(check(PurchaseOrderStatus.CONFIRMED, "2", TODAY,
                line("ST01", 4, 100, POQT, "Q1"), line("ST02", 4, 50, POQT, "Q1"))));
    }

    @Test
    public void notMoreThanWhatIsLeft() throws Exception {
        assertEquals("The quantity of Helmet (5) is more than what is left to order on quotation Q1 (4).",
                message(check(PurchaseOrderStatus.CONFIRMED, "2", TODAY, line("ST01", 5, 100, POQT, "Q1"))));
        //two lines of the same item count together
        assertEquals("The quantity of Helmet (5) is more than what is left to order on quotation Q1 (4).",
                message(check(PurchaseOrderStatus.CONFIRMED, "2", TODAY,
                        line("ST01", 3, 100, POQT, "Q1"), line("ST01", 2, 100, POQT, "Q1"))));
    }

    @Test
    public void onlyAwardedItems() throws Exception {
        //the substitute is ordered, not the item it replaced
        assertEquals("ST09 is not an awarded item of quotation Q1.",
                message(check(PurchaseOrderStatus.CONFIRMED, "2", TODAY, line("ST09", 1, 50, POQT, "Q1"))));
    }

    @Test
    public void onlyASelectedQuotation() throws Exception {
        assertEquals("Quotation Q1 is no longer selected, so it cannot be ordered.",
                message(check(PurchaseOrderStatus.CONFIRMED, "3", TODAY, line("ST01", 1, 100, POQT, "Q1"))));
        //fully ordered (posted) is still a valid source of this PO
        assertEquals("success",
                message(check(PurchaseOrderStatus.CONFIRMED, "5", TODAY, line("ST01", 1, 100, POQT, "Q1"))));
    }

    @Test
    public void anExpiredQuotationIsNotConfirmed() throws Exception {
        assertEquals("Quotation Q1 has expired and can no longer be ordered.",
                message(check(PurchaseOrderStatus.CONFIRMED, "2", TODAY.minusDays(1), line("ST01", 1, 100, POQT, "Q1"))));
        //approving a PO confirmed before the expiry is not blocked
        assertEquals("success",
                message(check(PurchaseOrderStatus.APPROVED, "2", TODAY.minusDays(1), line("ST01", 1, 100, POQT, "Q1"))));
    }

    @Test
    public void cancellingOrVoidingIsNotChecked() throws Exception {
        assertEquals("success", message(check(PurchaseOrderStatus.CANCELLED, "3", TODAY.minusDays(9),
                line("ST01", 99, 100, POQT, "Q1"))));
        assertEquals("success", message(check(PurchaseOrderStatus.VOID, "3", TODAY.minusDays(9),
                line("ST01", 99, 100, POQT, "Q1"))));
    }

    @Test
    public void quotationNotFound() throws Exception {
        PurchaseOrderValidator loValidator = new PurchaseOrderValidator() {
        };
        loValidator.setApplicationDriver(driver("D001", FakeResultSet.of()));
        loValidator.setMaster(master().build());
        loValidator.setDetail(new ArrayList<Object>(Arrays.asList((Object) line("ST01", 1, 100, POQT, "Q7"))));
        loValidator.setTransactionStatus(PurchaseOrderStatus.CONFIRMED);
        assertEquals("Quotation Q7 was not found.", message(loValidator.validateSourceLines()));
    }
}
