package ph.com.guanzongroup.cas.po.validator;

import static ph.com.guanzongroup.cas.po.validator.PurchaseOrderTestData.line;
import static ph.com.guanzongroup.cas.po.validator.PurchaseOrderTestData.master;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.when;

import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;
import ph.com.guanzongroup.cas.po.model.Model_PO_Master;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;
import org.json.simple.JSONObject;
import org.junit.Test;

/**
 * Vehicle rules (PurchaseOrder_Vehicle), WI-0020 Vehicle phase: the
 * Motorcycle rules for Auto Group 02 / 05 / 06 (owner 2026-12-11: "MC rules +
 * pre-owned cars"): direct-PO reason, no mixing of direct and sourced lines,
 * unit price above zero, whole units. A pre-owned PO gets no extra rule yet
 * (PO-ISS-33 / 34 open).
 */
public class PurchaseOrderVehicleValidatorTest {

    private static final String REASON = "Unit for walk-in buyer";

    private static JSONObject validate(String fsStatus, Model_PO_Master foMaster, Model_PO_Detail... faDetails) {
        PurchaseOrder_Vehicle loValidator = PurchaseOrderValidatorTest.setUp(new PurchaseOrder_Vehicle(), foMaster, faDetails);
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
        assertError("reason", save(master().remarks("").build(), direct("CAR01", 1, 1098000)));
        assertOk(save(master().remarks(REASON).build(), direct("CAR01", 1, 1098000)));
    }

    @Test
    public void sourcedPo_needsNoReason() {
        assertOk(save(master().remarks("").build(), fromRequest("CAR01", 1, 1098000), fromRequest("CAR02", 2, 899000)));
    }

    @Test
    public void directAndSourcedLines_cannotBeMixed() {
        JSONObject loResult = save(master().remarks(REASON).build(),
                fromRequest("CAR01", 1, 1098000), direct("CAR02", 1, 899000));
        assertError("cannot mix", loResult);
        assertEquals(1, loResult.get("tableRow"));
    }

    @Test
    public void everyLine_needsAPriceAboveZero() {
        JSONObject loResult = save(master().remarks(REASON).build(),
                direct("CAR01", 1, 1098000), direct("CAR02", 1, 0));
        assertError("unit price", loResult);
        assertEquals(1, loResult.get("tableRow"));
    }

    @Test
    public void quantity_mustBeWholeUnits() {
        assertError("whole units", save(master().remarks(REASON).build(), direct("CAR01", 1.5, 1098000)));
        assertOk(save(master().remarks(REASON).build(), direct("CAR01", 2, 1098000)));
    }

    @Test
    public void preOwnedPo_followsTheSameRulesForNow() {
        Model_PO_Master loMaster = master().remarks("").build();
        when(loMaster.getPreOwned()).thenReturn(true);
        assertError("reason", save(loMaster, direct("CAR01", 1, 650000)));

        Model_PO_Master loWithReason = master().remarks(REASON).build();
        when(loWithReason.getPreOwned()).thenReturn(true);
        assertOk(save(loWithReason, direct("CAR01", 1, 650000)));
    }

    @Test
    public void confirmation_runsTheSameRules() {
        assertError("reason", validate(PurchaseOrderStatus.CONFIRMED, master().remarks("").build(),
                direct("CAR01", 1, 1098000)));
        assertOk(validate(PurchaseOrderStatus.CONFIRMED, master().remarks(REASON).build(),
                direct("CAR01", 1, 1098000)));
    }

    @Test
    public void generalRules_stillApply() {
        assertError("Invalid Supplier", save(master().supplier("").remarks(REASON).build(), direct("CAR01", 1, 1098000)));
    }
}
