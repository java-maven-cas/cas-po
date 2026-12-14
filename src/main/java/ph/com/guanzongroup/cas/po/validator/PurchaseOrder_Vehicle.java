package ph.com.guanzongroup.cas.po.validator;

import java.sql.SQLException;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import org.json.simple.JSONObject;

/**
 * Purchase Order validator for the Vehicle industries (Auto Group - Honda
 * Cars 02, Auto Group - Nissan 05, Auto Group - Any 06).
 *
 * <p>
 * Runs the shared rules ({@link PurchaseOrderValidator}) and the General
 * Inventory rules ({@link PurchaseOrder_General}), then the same line rules as
 * Motorcycle (owner 2026-12-11: "MC rules + pre-owned cars"), on saving and on
 * confirmation:</p>
 * <ul>
 * <li>a PO is either all direct lines or all sourced lines (no mixing);</li>
 * <li>a direct PO needs the reason in Remarks (PO-BR-005);</li>
 * <li>every line needs a unit price above zero (PO-BR-011);</li>
 * <li>quantities are whole units.</li>
 * </ul>
 * A pre-owned PO (cPreOwned) gets no extra rule yet: what changes for
 * pre-owned units (engine / chassis per line, approver, printout) is still
 * open (PO-ISS-33 / 34). Rows with no item are ignored.
 */
public class PurchaseOrder_Vehicle extends PurchaseOrder_General {

    @Override
    protected JSONObject industryNewRules() throws SQLException, GuanzonException {
        JSONObject loJSON = super.industryNewRules();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }
        return vehicleRules();
    }

    @Override
    protected JSONObject industryConfirmedRules() throws SQLException, GuanzonException {
        JSONObject loJSON = super.industryConfirmedRules();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }
        return vehicleRules();
    }

    /** The Vehicle line and reason rules; "tableRow" points at the first bad line. */
    protected JSONObject vehicleRules() {
        return IndustryLineRules.check(this, true);
    }
}
