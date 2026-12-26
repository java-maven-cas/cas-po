package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.po.controller.TestKit.err;
import static ph.com.guanzongroup.cas.po.controller.TestKit.row;
import static ph.com.guanzongroup.cas.po.controller.TestKit.rows;
import static ph.com.guanzongroup.cas.po.controller.TestKit.smart;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;
import ph.com.guanzongroup.cas.po.model.Model_PO_Master;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;
import ph.com.guanzongroup.cas.po.validator.PurchaseOrderValidator;
import ph.com.guanzongroup.cas.poqt.controller.POQuotation;
import ph.com.guanzongroup.cas.poqt.controller.QuotationOrders;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Detail;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Master;
import ph.com.guanzongroup.cas.poqt.services.QuotationControllers;

/**
 * WI-0023 slice 4 (SQ-BR-026, SQ-BR-027): the PO's side of the quotation
 * link. Quotation Q1 awarded 10 of ST01 (line 1); line 2 (ST03) was removed
 * by the award.
 */
public class PurchaseOrderQuotationLinkTest {

    private static final Date TODAY = date(LocalDate.of(2026, 12, 22));
    private static final String POQT = PurchaseOrderStatus.SourceCode.POQUOTATION;

    private GRiderCAS gr;
    private PurchaseOrder po;
    private final List<Model_PO_Detail> lines = new ArrayList<>();
    private POQuotation quotation;
    private Model_PO_Quotation_Master quotationMaster;
    /** What other POs ordered of ST01. */
    private double orderedByOthers;
    private PurchaseOrderSourceDocuments docs;

    private static Date date(LocalDate fdDate) {
        return Date.from(fdDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    @Before
    public void setUp() throws Exception {
        gr = mock(GRiderCAS.class);
        doReturn(new java.sql.Timestamp(TODAY.getTime())).when(gr).getServerDate();

        Model_PO_Master loMaster = mock(Model_PO_Master.class);
        doReturn("PO1").when(loMaster).getTransactionNo();
        po = mock(PurchaseOrder.class);
        doReturn(loMaster).when(po).Master();
        doAnswer(i -> lines.size()).when(po).getDetailCount();
        doAnswer(i -> lines.get((Integer) i.getArgument(0))).when(po).Detail(anyInt());
        PurchaseOrderValidator loRules = smart(PurchaseOrderValidator.class);
        doReturn(loRules).when(po).rules(anyString());
        doReturn(loRules).when(po).rules();

        quotationMaster = mock(Model_PO_Quotation_Master.class);
        doReturn("Q1").when(quotationMaster).getTransactionNo();
        doReturn("2").when(quotationMaster).getTransactionStatus();
        doReturn(TODAY).when(quotationMaster).getValidityDate();
        quotation = smart(POQuotation.class);
        doReturn(quotationMaster).when(quotation).Master();
        doReturn(POQT).when(quotation).getSourceCode();
        doReturn(2).when(quotation).getDetailCount();
        Model_PO_Quotation_Detail loLine1 = quotationLine(1, "ST01", 10.0, true);
        Model_PO_Quotation_Detail loLine2 = quotationLine(2, "ST03", 5.0, false);
        doReturn(loLine1).when(quotation).Detail(0);
        doReturn(loLine2).when(quotation).Detail(1);
        QuotationControllers loControllers = mock(QuotationControllers.class);
        doReturn(quotation).when(loControllers).POQuotation();

        docs = new PurchaseOrderSourceDocuments(po, gr, () -> null, () -> loControllers, () -> {
            lines.add(poLine(null, null, 0));
            return TestKit.ok();
        }) {
            @Override
            protected QuotationOrders loadOrders(String fsQuotationNo) throws java.sql.SQLException {
                GRiderCAS loGRider = mock(GRiderCAS.class);
                when(loGRider.executeQuery(contains("FROM PO_Quotation_Detail"))).thenReturn(rows(
                        row("nEntryNox", 1, "sStockIDx", "ST01", "sDescript", "Helmet", "sReplacID", "",
                                "sReplacDs", "", "nQuantity", 10.0)));
                when(loGRider.executeQuery(contains("FROM PO_Master"))).thenReturn(
                        rows(row("sStockIDx", "ST01", "nQuantity", orderedByOthers)));
                return QuotationOrders.load(loGRider, fsQuotationNo, "PO1");
            }
        };
    }

    private static Model_PO_Quotation_Detail quotationLine(int fnEntry, String fsStock, double fnQuantity, boolean fbIncluded) {
        Model_PO_Quotation_Detail loLine = mock(Model_PO_Quotation_Detail.class);
        doReturn("Q1").when(loLine).getTransactionNo();
        doReturn(fnEntry).when(loLine).getEntryNo();
        doReturn(fsStock).when(loLine).getStockId();
        doReturn("").when(loLine).getReplaceId();
        doReturn(fnQuantity).when(loLine).getQuantity();
        doReturn(100.0).when(loLine).getUnitPrice();
        doReturn(fbIncluded).when(loLine).isReverse();
        return loLine;
    }

    private static Model_PO_Detail poLine(String fsSourceNo, String fsStock, double fnQuantity) {
        Model_PO_Detail loLine = mock(Model_PO_Detail.class);
        doReturn(fsSourceNo).when(loLine).getSouceNo();
        doReturn(fsSourceNo == null ? null : POQT).when(loLine).getSouceCode();
        doReturn(fsStock).when(loLine).getStockID();
        doReturn(fnQuantity).when(loLine).getQuantity();
        return loLine;
    }

    // =====================================================================
    // Closing (SQ-BR-027)
    // =====================================================================
    @Test
    public void postedWhenThisPOOrdersTheRest() throws Exception {
        orderedByOthers = 6;
        lines.add(poLine("Q1", "ST01", 4));
        docs.prepare(PurchaseOrderStatus.CONFIRMED, null);
        assertEquals("success", docs.updateQuotationStatus(PurchaseOrderStatus.CONFIRMED).get("result"));
        verify(quotation).PostTransaction("Fully ordered.");
    }

    @Test
    public void staysSelectedWhileSomethingIsLeft() throws Exception {
        orderedByOthers = 2;
        lines.add(poLine("Q1", "ST01", 4));
        docs.prepare(PurchaseOrderStatus.CONFIRMED, null);
        docs.updateQuotationStatus(PurchaseOrderStatus.CONFIRMED);
        verify(quotation, never()).PostTransaction(anyString());
        verify(quotation, never()).ApproveTransaction(anyString());
    }

    @Test
    public void cancellingThePOReopensAFullyOrderedQuotation() throws Exception {
        doReturn("5").when(quotationMaster).getTransactionStatus();
        orderedByOthers = 6;
        lines.add(poLine("Q1", "ST01", 4));
        docs.prepare(PurchaseOrderStatus.CANCELLED, null);
        docs.updateQuotationStatus(PurchaseOrderStatus.CANCELLED);
        verify(quotation).ApproveTransaction("No longer fully ordered.");
    }

    @Test
    public void aReturnedPOStillCounts() throws Exception {
        doReturn("5").when(quotationMaster).getTransactionStatus();
        orderedByOthers = 6;
        lines.add(poLine("Q1", "ST01", 4));
        docs.prepare(PurchaseOrderStatus.RETURNED, null);
        docs.updateQuotationStatus(PurchaseOrderStatus.RETURNED);
        verify(quotation, never()).ApproveTransaction(anyString());
    }

    @Test
    public void aRemovedLineReopensTheQuotation() throws Exception {
        doReturn("5").when(quotationMaster).getTransactionStatus();
        orderedByOthers = 6;
        List<ph.com.guanzongroup.appdriver.agent.services.Model> laRemoved = new ArrayList<>();
        laRemoved.add(poLine("Q1", "ST01", 4));
        docs.prepare(PurchaseOrderStatus.CONFIRMED, laRemoved);
        docs.updateQuotationStatus(PurchaseOrderStatus.CONFIRMED);
        verify(quotation).ApproveTransaction("No longer fully ordered.");
    }

    @Test
    public void aStatusErrorIsReturned() throws Exception {
        orderedByOthers = 10;
        lines.add(poLine("Q1", "ST01", 0));
        doReturn(err("Not posted")).when(quotation).PostTransaction(anyString());
        docs.prepare(PurchaseOrderStatus.CONFIRMED, null);
        assertEquals("Not posted", docs.updateQuotationStatus(PurchaseOrderStatus.CONFIRMED).get("message"));
    }

    // =====================================================================
    // Adding the lines (SQ-BR-025, SQ-BR-026)
    // =====================================================================
    @Test
    public void addsWhatIsLeftOfTheAwardedLines() throws Exception {
        orderedByOthers = 6;
        lines.add(poLine(null, null, 0)); //the empty last row
        assertEquals("success", docs.addQuotationLines("Q1").get("result"));
        Model_PO_Detail loAdded = lines.get(0);
        verify(loAdded).setQuantity(4.0);
        verify(loAdded).setRecordOrder(10.0); //the quoted quantity
        verify(loAdded).setStockID("ST01");
        verify(loAdded, org.mockito.Mockito.atLeastOnce()).setUnitPrice(100.0); //no discount or VAT: the quoted price
        assertEquals(2, lines.size()); //only line 1; line 2 was removed by the award
    }

    @Test
    public void nothingLeftToOrder() throws Exception {
        orderedByOthers = 10;
        lines.add(poLine(null, null, 0));
        assertEquals("Everything awarded on quotation Q1 is already ordered.", docs.addQuotationLines("Q1").get("message"));
    }

    @Test
    public void onlyASelectedUnexpiredQuotation() throws Exception {
        lines.add(poLine(null, null, 0));
        doReturn("5").when(quotationMaster).getTransactionStatus();
        assertEquals("Quotation Q1 is not selected, or everything awarded on it is already ordered.",
                docs.addQuotationLines("Q1").get("message"));

        doReturn("2").when(quotationMaster).getTransactionStatus();
        doReturn(date(LocalDate.of(2026, 12, 21))).when(quotationMaster).getValidityDate();
        assertEquals("Quotation Q1 has expired and can no longer be ordered.", docs.addQuotationLines("Q1").get("message"));
    }

    @Test
    public void theLookupOffersQuotationsWithSomethingLeft() throws Exception {
        String lsCondition = QuotationOrders.hasRemainingCondition("a", "b");
        assertEquals(true, lsCondition.contains("b.cReversex = '+'"));
        assertEquals(true, lsCondition.contains("y.sStockIDx = IF(IFNULL(b.sReplacID, '') = '', b.sStockIDx, b.sReplacID)"));
        assertEquals(true, lsCondition.contains("x.cTranStat NOT IN ('3', '4')"));
    }
}
