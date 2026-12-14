package ph.com.guanzongroup.cas.po.validator;

import java.sql.SQLException;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import org.json.simple.JSONObject;

/**
 * Purchase Order validator for the Mobile Phone industry (WI-0020, MP phase).
 *
 * <p>
 * Runs the shared rules ({@link PurchaseOrderValidator}) and the General
 * Inventory rules ({@link PurchaseOrder_General}), then, on saving and on
 * confirmation, the rules the owner decided for every industry and switched
 * on for Mobile Phone on 2026-12-11 ({@link IndustryLineRules}): no mixing of
 * direct and sourced lines, a reason for a direct PO, prices above zero.
 * Whole quantities are not checked here: the MP screens already take whole
 * numbers only (PurchaseOrderProfile.UNITS_BARCODE), as before.</p>
 *
 * <p>
 * The bundle / promo information (sAddlInfo, PO-BR-030) is optional, so it
 * has no rule.</p>
 */
public class PurchaseOrder_MP extends PurchaseOrder_General {

    @Override
    protected JSONObject industryNewRules() throws SQLException, GuanzonException {
        JSONObject loJSON = super.industryNewRules();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }
        return mobilePhoneRules();
    }

    @Override
    protected JSONObject industryConfirmedRules() throws SQLException, GuanzonException {
        JSONObject loJSON = super.industryConfirmedRules();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }
        return mobilePhoneRules();
    }

    /** The Mobile Phone line and reason rules; "tableRow" points at the first bad line. */
    protected JSONObject mobilePhoneRules() {
        return IndustryLineRules.check(this, false);
    }
}
