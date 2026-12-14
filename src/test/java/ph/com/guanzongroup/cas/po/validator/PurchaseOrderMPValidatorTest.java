package ph.com.guanzongroup.cas.po.validator;

import static ph.com.guanzongroup.cas.po.validator.PurchaseOrderTestData.line;
import static ph.com.guanzongroup.cas.po.validator.PurchaseOrderTestData.master;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;
import ph.com.guanzongroup.cas.po.model.Model_PO_Master;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;
import org.json.simple.JSONObject;
import org.junit.Test;

/**
 * Mobile Phone rules (PurchaseOrder_MP), WI-0020 MP phase: the rules decided
 * for every industry (APR-0009) switched on for Mobile Phone by the owner on
 * 2026-12-11: direct-PO reason, no mixing of direct and sourced lines, unit
 * price above zero. No whole-unit check in the rules (the MP screens take
 * whole numbers only).
 */
public class PurchaseOrderMPValidatorTest {

    private static final String REASON = "New model launch stock";

    private static JSONObject validate(String fsStatus, Model_PO_Master foMaster, Model_PO_Detail... faDetails) {
        PurchaseOrder_MP loValidator = PurchaseOrderValidatorTest.setUp(new PurchaseOrder_MP(), foMaster, faDetails);
        loValidator.setTransactionStatus(fsStatus);
        return loValidator.validate();
    }

    private static JSONObject save(Model_PO_Master foMaster, Model_PO_Detail... faDetails) {
        return validate(PurchaseOrderStatus.OPEN, foMaster, faDetails);
    }

    private static Model_PO_Detail direct(String fsStockId, double fnQuantity, double fnPrice) {
        return line(fsStockId, fnQuantity, fnPrice, "", "");
    }

    private static Model_PO_Detail fromRequest(String fsStockId, double fnQuantity, double fnPrice) {
        return line(fsStockId, fnQuantity, fnPrice, PurchaseOrderStatus.SourceCode.STOCKREQUEST, "M001SR000001");
    }

    private static void assertOk(JSONObject foResult) {
        assertEquals("expected success but got: " + foResult, "success", foResult.get("result"));
    }

    private static void assertError(String fsMessagePart, JSONObject foResult) {
        assertEquals("expected an error but got: " + foResult, "error", foResult.get("result"));
        String lsMessage = String.valueOf(foResult.get("message"));
        assertTrue("message \"" + lsMessage + "\" should contain \"" + fsMessagePart + "\"",
                lsMessage.contains(fsMessagePart));
    }

    @Test
    public void directPo_needsAReasonInRemarks() {
        assertError("reason", save(master().remarks("").build(), direct("MP001", 5, 12999)));
        assertError("reason", save(master().remarks(null).build(), direct("MP001", 5, 12999)));
        assertOk(save(master().remarks(REASON).build(), direct("MP001", 5, 12999)));
    }

    @Test
    public void sourcedPo_needsNoReason() {
        assertOk(save(master().remarks("").build(), fromRequest("MP001", 5, 12999), fromRequest("MP002", 2, 8999)));
    }

    @Test
    public void directAndSourcedLines_cannotBeMixed() {
        JSONObject loResult = save(master().remarks(REASON).build(),
                fromRequest("MP001", 1, 12999), direct("MP002", 1, 8999));
        assertError("cannot mix", loResult);
        assertEquals(1, loResult.get("tableRow"));
    }

    @Test
    public void everyLine_needsAPriceAboveZero() {
        //freebies go in the bundle / promo information, not as P0 lines (PO-ISS-18)
        JSONObject loResult = save(master().remarks(REASON).build(),
                direct("MP001", 1, 12999), direct("MP003", 1, 0));
        assertError("unit price", loResult);
        assertEquals(1, loResult.get("tableRow"));
    }

    @Test
    public void quantity_isNotCheckedForWholeUnits() {
        //the MP screens already take whole numbers; the rule stays Motorcycle-only
        assertOk(save(master().remarks(REASON).build(), direct("MP001", 1.5, 12999)));
    }

    @Test
    public void confirmation_runsTheSameRules() {
        assertError("reason", validate(PurchaseOrderStatus.CONFIRMED, master().remarks("").build(),
                direct("MP001", 1, 12999)));
        assertOk(validate(PurchaseOrderStatus.CONFIRMED, master().remarks(REASON).build(),
                direct("MP001", 1, 12999)));
    }

    @Test
    public void generalRules_stillApply() {
        assertError("Invalid Supplier", save(master().supplier("").remarks(REASON).build(), direct("MP001", 1, 12999)));
    }
}
