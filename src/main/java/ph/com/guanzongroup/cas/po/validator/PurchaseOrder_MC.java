package ph.com.guanzongroup.cas.po.validator;

import java.sql.SQLException;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import org.json.simple.JSONObject;

/**
 * Purchase Order validator for the Motorcycle industry (units and spare parts).
 *
 * <p>
 * Runs the shared rules ({@link PurchaseOrderValidator}) and the General
 * Inventory rules ({@link PurchaseOrder_General}), then the Motorcycle rules
 * decided by the project owner (WI-0020 Phase A, APR-0009), on saving and on
 * confirmation:</p>
 * <ul>
 * <li>a PO is either all direct lines or all sourced lines (no mixing);</li>
 * <li>a direct PO needs the reason in Remarks (PO-BR-005);</li>
 * <li>every line needs a unit price above zero (PO-BR-011);</li>
 * <li>quantities are whole units (spare parts follow the same rule).</li>
 * </ul>
 * Rows with no item are ignored (they are dropped before saving).
 */
public class PurchaseOrder_MC extends PurchaseOrder_General {

    @Override
    protected JSONObject industryNewRules() throws SQLException, GuanzonException {
        JSONObject loJSON = super.industryNewRules();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }
        return motorcycleRules();
    }

    @Override
    protected JSONObject industryConfirmedRules() throws SQLException, GuanzonException {
        JSONObject loJSON = super.industryConfirmedRules();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }
        return motorcycleRules();
    }

    /** The Motorcycle line and reason rules; "tableRow" points at the first bad line. */
    protected JSONObject motorcycleRules() {
        //shared with the other industries as they roll out (IndustryLineRules); MC adds whole units
        return IndustryLineRules.check(this, true);
    }
}
