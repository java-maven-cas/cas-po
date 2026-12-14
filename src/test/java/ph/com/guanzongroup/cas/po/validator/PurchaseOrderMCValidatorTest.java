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
 * Motorcycle rules (PurchaseOrder_MC), WI-0020 Phase A, decided by the project
 * owner (APR-0009): direct-PO reason (PO-BR-005 / PO-ISS-04 row 9), no mixing
 * of direct and sourced lines, unit price above zero, whole-unit quantities
 * (PO-ISS-21). Spare parts under the Motorcycle industry follow the same rules.
 */
public class PurchaseOrderMCValidatorTest {

    private static final String REASON = "Urgent restock for the branch launch";

    /** Motorcycle validator for the status being validated (the PO itself is OPEN). */
    private static JSONObject validate(String fsStatus, Model_PO_Master foMaster, Model_PO_Detail... faDetails) {
        PurchaseOrder_MC loValidator = PurchaseOrderValidatorTest.setUp(new PurchaseOrder_MC(), foMaster, faDetails);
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

    // =====================================================================
    // Direct PO reason
    // =====================================================================
    @Test
    public void directPo_needsAReasonInRemarks() {
        assertError("reason", save(master().remarks("").build(), direct("MC001", 1, 75000)));
        assertError("reason", save(master().remarks("   ").build(), direct("MC001", 1, 75000)));
        assertError("reason", save(master().remarks(null).build(), direct("MC001", 1, 75000)));
        assertOk(save(master().remarks(REASON).build(), direct("MC001", 1, 75000)));
    }

    @Test
    public void sourcedPo_needsNoReason() {
        assertOk(save(master().remarks("").build(), fromRequest("MC001", 2, 75000), fromRequest("MC002", 1, 82000)));
    }

    // =====================================================================
    // No mixing of direct and sourced lines
    // =====================================================================
    @Test
    public void directAndSourcedLines_cannotBeMixed() {
        JSONObject loResult = save(master().remarks(REASON).build(),
                fromRequest("MC001", 1, 75000), direct("MC002", 1, 82000));
        assertError("cannot mix", loResult);
        assertEquals(1, loResult.get("tableRow"));
    }

    // =====================================================================
    // Unit price above zero
    // =====================================================================
    @Test
    public void everyLine_needsAPriceAboveZero() {
        JSONObject loResult = save(master().remarks(REASON).build(),
                direct("MC001", 1, 75000), direct("MC002", 1, 0));
        assertError("unit price", loResult);
        assertEquals(1, loResult.get("tableRow"));

        assertError("unit price", save(master().remarks(REASON).build(), direct("MC001", 1, -1)));
    }

    @Test
    public void missingPrice_isRejected() {
        Model_PO_Detail loLine = PurchaseOrderTestData.detail("MC001", 1);  //no unit price stubbed (null)
        assertError("unit price", save(master().remarks(REASON).build(), loLine));
    }

    // =====================================================================
    // Whole units
    // =====================================================================
    @Test
    public void quantities_mustBeWholeUnits() {
        JSONObject loResult = save(master().remarks(REASON).build(),
                direct("MC001", 2, 75000), direct("SP001", 1.5, 350));
        assertError("whole", loResult);
        assertEquals(1, loResult.get("tableRow"));

        assertOk(save(master().remarks(REASON).build(), direct("MC001", 2, 75000), direct("SP001", 3, 350)));
    }

    // =====================================================================
    // Scope of the rules
    // =====================================================================
    @Test
    public void emptyRows_areIgnored() {
        assertOk(save(master().remarks(REASON).build(), direct("MC001", 1, 75000), direct("", 0, 0)));
    }

    @Test
    public void confirmation_runsTheSameRules() {
        assertError("reason", validate(PurchaseOrderStatus.CONFIRMED, master().remarks("").build(),
                direct("MC001", 1, 75000)));
        assertError("whole", validate(PurchaseOrderStatus.CONFIRMED, master().remarks(REASON).build(),
                direct("MC001", 0.5, 75000)));
        assertOk(validate(PurchaseOrderStatus.CONFIRMED, master().remarks(REASON).build(),
                direct("MC001", 1, 75000)));
    }

    @Test
    public void generalRules_stillApply() {
        //advance payment rule of PurchaseOrder_General
        assertError("no Adv Rate and Adv Amount",
                save(master().remarks(REASON).advance(0, 0).build(), direct("MC001", 1, 75000)));
        //shared rule of PurchaseOrderValidator
        assertError("Invalid Supplier", save(master().supplier("").remarks(REASON).build(), direct("MC001", 1, 75000)));
    }
}
