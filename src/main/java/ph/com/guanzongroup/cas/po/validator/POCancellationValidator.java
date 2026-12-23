package ph.com.guanzongroup.cas.po.validator;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Date;
import java.util.logging.Level;
import java.util.logging.Logger;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.constant.UserRight;
import ph.com.guanzongroup.appdriver.iface.GValidator;
import ph.com.guanzongroup.cas.invx.InvTransCons;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.cas.po.status.POCancellationStatus;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Detail;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Master;

/**
 *
 * @author MNV t4
 */
public class POCancellationValidator implements GValidator {

    GRiderCAS poGRider;
    String psTranStat;
    JSONObject poJSON;

    Model_PO_Cancellation_Master poMaster;
    ArrayList<Model_PO_Cancellation_Detail> paDetail;

    String SOURCE_CD = InvTransCons.PURCHASE_ORDER_CANCELLATION;

    @Override
    public void setApplicationDriver(Object applicationDriver) {
        poGRider = (GRiderCAS) applicationDriver;
    }

    @Override
    public void setTransactionStatus(String transactionStatus) {
        psTranStat = transactionStatus;
    }

    @Override
    public void setMaster(Object value) {
        poMaster = (Model_PO_Cancellation_Master) value;
    }

    @SuppressWarnings("unchecked")
    @Override
    public void setDetail(ArrayList<Object> value) {
        paDetail = (ArrayList<Model_PO_Cancellation_Detail>) (ArrayList<?>) value;
    }

    @Override
    public void setOthers(ArrayList<Object> value) {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    @Override
    public JSONObject validate() {
        //validate status change request
        JSONObject loJson = validateStatusChange(poMaster, psTranStat);
        if (!"success".equals((String) loJson.get("result"))) {
            return loJson;
        }
        
        try {
            switch (psTranStat) {
                case POCancellationStatus.OPEN:
                    return validateNew();
                case POCancellationStatus.CONFIRMED:
                    return validateConfirmed();
                case POCancellationStatus.POSTED:
                    return validatePosted();
                case POCancellationStatus.CANCELLED:
                    return validateCancelled();
                case POCancellationStatus.VOID:
                    return validateVoid();
                default:
                    poJSON = new JSONObject();
                    poJSON.put("result", "error");
                    poJSON.put("message", "unsupported function");
            }
        } catch (SQLException | GuanzonException ex) {
            Logger.getLogger(POCancellationValidator.class.getName()).log(Level.SEVERE, null, ex);
            poJSON = new JSONObject();
            poJSON.put("result", "error");
            poJSON.put("message", ex.getMessage());
        }

        return poJSON;
    }

    private JSONObject validateNew() throws SQLException {
        poJSON = new JSONObject();
        boolean isRequiredApproval = false;

        if (poMaster.getTransactionDate() == null) {
            poJSON.put("result", "error");
            poJSON.put("message", "Invalid Transaction Date.");
            return poJSON;
        }

        //change transaction date 
        if (poMaster.getTransactionDate().after((Date) poGRider.getServerDate())
                && poMaster.getTransactionDate().before((Date) poGRider.getServerDate())) {
            poJSON.put("message", "Change of transaction date are not allowed.! Approval is Required");
            isRequiredApproval = true;
        }
        if (checksIndustry() && (poMaster.getIndustryId() == null || poMaster.getIndustryId().isEmpty())) {
            poJSON.put("result", "error");
            poJSON.put("message", "Industry is not set.");
            return poJSON;
        }
//        if (poMaster.getBranchCode() == null || poMaster.getBranchCode().isEmpty()) {
//            poJSON.put("result", "error");
//            poJSON.put("message", "Branch is not set.");
//            return poJSON;
//        }
        if (poMaster.getSourceNo() == null || poMaster.getSourceNo().isEmpty()) {
            poJSON.put("result", "error");
            //WI-0024 (F6): the message used to say "Bank Account is not set."
            poJSON.put("message", "Purchase order is not set.");
            return poJSON;
        }

        int lnDetailCount = 0;
        for (int lnCtr = 0; lnCtr < paDetail.size(); lnCtr++) {
            if (paDetail.get(lnCtr).getStockId() != null
                    && !paDetail.get(lnCtr).getStockId().isEmpty()) {
                if (paDetail.get(lnCtr).getQuantity() > 0) {
                    lnDetailCount++;
                }
            }
        }

        if (lnDetailCount <= 0) {
            poJSON.put("result", "error");
            poJSON.put("message", "Detail is not set.");
            return poJSON;
        }

        poJSON.put("result", "success");
        poJSON.put("isRequiredApproval", isRequiredApproval);

        return poJSON;
    }

    private JSONObject validateConfirmed() throws SQLException, GuanzonException {
        poJSON = new JSONObject();
        boolean isRequiredApproval = false;

        if (poGRider.getUserLevel() <= UserRight.ENCODER) {
            isRequiredApproval = true;
        }
        if (poMaster.getTransactionDate() == null) {
            poJSON.put("result", "error");
            poJSON.put("message", "Invalid Transaction Date.");
            return poJSON;
        }

        if (checksIndustry() && poMaster.getIndustryId() == null) {
            poJSON.put("result", "error");
            poJSON.put("message", "Industry is not set.");
            return poJSON;
        }

        int lnDetailCount = 0;
        for (int lnCtr = 0; lnCtr < paDetail.size(); lnCtr++) {
            if (paDetail.get(lnCtr).getStockId() != null
                    && !paDetail.get(lnCtr).getStockId().isEmpty()) {
                double lnOrder = Double.valueOf(String.valueOf(paDetail.get(lnCtr).PurchaseOrderDetail().getQuantity()));
                double lnServed = Double.valueOf(String.valueOf(paDetail.get(lnCtr).PurchaseOrderDetail().getReceivedQuantity()));
                double lnprevCancelled = Double.valueOf(String.valueOf(paDetail.get(lnCtr).PurchaseOrderDetail().getCancelledQuantity()));
                double lnCanceled = paDetail.get(lnCtr).getQuantity();
                if (lnOrder < (lnServed + lnprevCancelled + lnCanceled)) {
                    poJSON.put("result", "error");
                    poJSON.put("message", "Detail Cancelled Quantity already exceed Order Quantity. Row = " + lnCtr);
                    return poJSON;
                }
                lnDetailCount++;

            }
        }

        if (lnDetailCount <= 0) {
            poJSON.put("result", "error");
            poJSON.put("message", "Detail is not set.");
            return poJSON;
        }

        if (poGRider.getUserLevel()
                <= UserRight.ENCODER) {
            isRequiredApproval = true;
        }

        poJSON.put(
                "result", "success");
        poJSON.put(
                "isRequiredApproval", isRequiredApproval);

        return poJSON;
    }

    private JSONObject validatePosted() {
        poJSON = new JSONObject();
        boolean isRequiredApproval = false;
        if (poGRider.getUserLevel() <= UserRight.ENCODER) {
            isRequiredApproval = true;
        }

        int lnDetailCount = 0;
        for (int lnCtr = 0; lnCtr < paDetail.size(); lnCtr++) {
            if (paDetail.get(lnCtr).getStockId() != null
                    && !paDetail.get(lnCtr).getStockId().isEmpty()) {

                lnDetailCount++;

            }
        }

        if (lnDetailCount <= 0) {
            poJSON.put("result", "error");
            poJSON.put("message", "Detail is not set.");
            return poJSON;
        }

        poJSON.put("result", "success");
        poJSON.put("isRequiredApproval", isRequiredApproval);
        return poJSON;
    }

    private JSONObject validateCancelled() throws SQLException {
        boolean isRequiredApproval = false;
        poJSON = new JSONObject();

        if (poGRider.getUserLevel() <= UserRight.ENCODER) {
            isRequiredApproval = true;
        }
        poJSON.put("result", "success");
        poJSON.put("isRequiredApproval", isRequiredApproval);
        return poJSON;
    }

    private JSONObject validateVoid() throws SQLException {
        boolean isRequiredApproval = false;
        poJSON = new JSONObject();

        if (poGRider.getUserLevel() <= UserRight.ENCODER) {
            isRequiredApproval = true;
        }
        poJSON.put("result", "success");
//        poJSON.put("isRequiredApproval", isRequiredApproval);
        return poJSON;
    }

    /** General skips the industry check (commented out in cas-purchasing's POCancellation_General). */
    protected boolean checksIndustry() {
        return true;
    }

    /**
     * cas-purchasing StatusChangeValidator.validatePOCancellationStatChange, unchanged
     * (it compares against the PO Quotation Request status codes, as before).
     */
    /**
     * NOTE: kept as found - this rule used the PO Quotation Request codes of
     * cas-purchasing (posted "5", returned "9"). WI-0022 changed the request's
     * codes, so the old values are kept here and PO Cancellation behaves as
     * before.
     */
    private static final class LegacyStatus {

        static final String OPEN = "0";
        static final String CONFIRMED = "1";
        static final String CANCELLED = "3";
        static final String VOID = "4";
        static final String POSTED = "5";
        static final String RETURNED = "9";

        private LegacyStatus() {
        }
    }
    static JSONObject validateStatusChange(Model_PO_Cancellation_Master foMaster, String fsTranStat) {
        return validateStatusChange(foMaster.getTransactionStatus(), fsTranStat);
    }

    /** The same rule from the current status code. */
    static JSONObject validateStatusChange(String fsCurrStat, String fsTranStat) {
        String lsCurrStat = fsCurrStat.toUpperCase();
        JSONObject loJson = new JSONObject();
        if ("ABCDEFGHIJ".contains(lsCurrStat)) {
            lsCurrStat = String.valueOf(lsCurrStat.getBytes()[0] - 64);
        }
        switch (fsTranStat) {
            case LegacyStatus.CONFIRMED:
                if (fsTranStat.equalsIgnoreCase(lsCurrStat)) {
                    return statusError(loJson, "Transaction was already confirmed.");
                } else if (!lsCurrStat.equalsIgnoreCase(LegacyStatus.OPEN)
                        && !lsCurrStat.equalsIgnoreCase(LegacyStatus.RETURNED)) {
                    return statusError(loJson, "Transaction confirmation failed! Please check transaction status.");
                }
                break;
            case LegacyStatus.POSTED:
                if (fsTranStat.equalsIgnoreCase(lsCurrStat)) {
                    return statusError(loJson, "Transaction was already posted.");
                } else if (!lsCurrStat.equalsIgnoreCase(LegacyStatus.CONFIRMED)) {
                    return statusError(loJson, "Transaction posting failed! Please check transaction status.");
                }
                break;
            case LegacyStatus.CANCELLED:
                if (fsTranStat.equalsIgnoreCase(lsCurrStat)) {
                    return statusError(loJson, "Transaction was already CANCELLED.");
                } else if (!lsCurrStat.equalsIgnoreCase(LegacyStatus.CONFIRMED)
                        && !lsCurrStat.equalsIgnoreCase(LegacyStatus.RETURNED)) {
                    return statusError(loJson, "Transaction CANCELLATION failed! Please check transaction status.");
                }
                break;
            case LegacyStatus.VOID:
                if (fsTranStat.equalsIgnoreCase(lsCurrStat)) {
                    return statusError(loJson, "Transaction was already tagged VOID.");
                } else if (!lsCurrStat.equalsIgnoreCase(LegacyStatus.OPEN)
                        && !lsCurrStat.equalsIgnoreCase(LegacyStatus.RETURNED)) {
                    return statusError(loJson, "Transaction tagging to VOID failed! Please check transaction status.");
                }
                break;
            default:
                break;
        }
        loJson.put("result", "success");
        return loJson;
    }

    @SuppressWarnings("unchecked")
    private static JSONObject statusError(JSONObject foJson, String fsMessage) {
        foJson.put("result", "error");
        foJson.put("message", fsMessage);
        return foJson;
    }
}
