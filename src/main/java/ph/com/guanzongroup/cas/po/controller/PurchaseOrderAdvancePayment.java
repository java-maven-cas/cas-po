package ph.com.guanzongroup.cas.po.controller;

import static ph.com.guanzongroup.cas.po.utility.Results.error;
import static ph.com.guanzongroup.cas.po.utility.Results.isSuccess;
import static ph.com.guanzongroup.cas.po.utility.Results.success;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.cas.po.model.Model_PO_Master;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.cas.po.hook.PaymentRequestWriter;
import ph.com.guanzongroup.cas.po.hook.PaymentRequestWriters;
import ph.com.guanzongroup.cas.fund.controller.Payee;
import ph.com.guanzongroup.cas.fund.services.FundControllers;

/**
 * Payment request (PRF) for a PO's advance payment, created when the PO is
 * approved.
 *
 * <ul>
 * <li>{@link #prepare()} builds it before the approval's DB transaction;</li>
 * <li>{@link #save()} saves it (with the PO's attachments) inside it.</li>
 * </ul>
 *
 * The payment request itself is written by the registered
 * {@link PaymentRequestWriter} (PaymentRequest is still in cas-cashflow; cas-app
 * holds the bridge).
 *
 * Advance = net total x rate% + fixed amount (4 decimals).
 */
public class PurchaseOrderAdvancePayment {

    private static final Logger LOG = Logger.getLogger(PurchaseOrderAdvancePayment.class.getName());
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final PurchaseOrder poPO;
    private final GRiderCAS poGRider;
    private final Supplier<FundControllers> poCashflow;
    private final Supplier<PaymentRequestWriter> poWriter;

    private PaymentRequestWriter.PreparedRequest poPaymentRequest;
    private String psPayeeId;

    /** The payee search uses cas-fund; the payment request, the registered {@link PaymentRequestWriter}. */
    public PurchaseOrderAdvancePayment(PurchaseOrder foPO, GRiderCAS foGRider, Supplier<FundControllers> foCashflow) {
        this(foPO, foGRider, foCashflow, PaymentRequestWriters::registered);
    }

    public PurchaseOrderAdvancePayment(PurchaseOrder foPO, GRiderCAS foGRider, Supplier<FundControllers> foCashflow,
            Supplier<PaymentRequestWriter> foWriter) {
        poPO = foPO;
        poGRider = foGRider;
        poCashflow = foCashflow;
        poWriter = foWriter;
    }

    /** Whether the PO asks for an advance payment with a rate or an amount. */
    public boolean isRequired() {
        Model_PO_Master loMaster = poPO.Master();
        return loMaster.getWithAdvPaym()
                && (money(loMaster.getDownPaymentRatesAmount()).signum() > 0
                || money(loMaster.getDownPaymentRatesPercentage()).signum() > 0);
    }

    /** Advance payment amount: net total x rate% + fixed amount. */
    public BigDecimal getAmount() {
        Model_PO_Master loMaster = poPO.Master();
        return money(loMaster.getNetTotal())
                .multiply(money(loMaster.getDownPaymentRatesPercentage()))
                .divide(HUNDRED, 4, RoundingMode.HALF_UP)
                .add(money(loMaster.getDownPaymentRatesAmount()));
    }

    /** Looks up the payee of a supplier. */
    public JSONObject searchPayee(String fsSupplierId) throws SQLException, GuanzonException {
        Payee loPayee = poCashflow.get().Payee();
        loPayee.setRecordStatus("1");

        JSONObject loJSON = loPayee.searchPayee(fsSupplierId);
        if (isSuccess(loJSON)) {
            psPayeeId = (String) loJSON.get("sPayeeIDx");
        }
        return loJSON;
    }

    public String getPayeeId() {
        return psPayeeId;
    }

    /**
     * Builds the payment request when the PO needs one (nothing to do
     * otherwise), through the registered {@link PaymentRequestWriter} (cas-app's
     * bridge to cas-cashflow). Same values as before: the PO's date, branch,
     * remarks, industry, company, source, the supplier's payee, the advance as
     * total and as the one detail line, status confirmed.
     */
    public JSONObject prepare() {
        poPaymentRequest = null;
        if (!isRequired()) {
            return success();
        }

        try {
            PaymentRequestWriter loWriter = poWriter.get();
            if (loWriter == null) {
                return error("Unable to create the advance payment request: no payment request writer is registered"
                        + " (cas-app's cashflow bridge is missing).");
            }

            Model_PO_Master loMaster = poPO.Master();
            searchPayee(loMaster.getSupplierID());

            PaymentRequestWriter.AdvancePayment loPayment = new PaymentRequestWriter.AdvancePayment(
                    loMaster.getTransactionDate(),
                    loMaster.getDestinationID(),
                    poGRider.isMainOffice() || poGRider.isWarehouse() ? poGRider.getDepartment() : null,
                    loMaster.getRemarks(),
                    loMaster.getIndustryID(),
                    loMaster.getCompanyID(),
                    poPO.getSourceCode(),
                    loMaster.getTransactionNo(),
                    psPayeeId,
                    getAmount().doubleValue(),
                    PurchaseOrderStatus.CONFIRMED);

            poPaymentRequest = loWriter.prepare(poGRider, loPayment);
            return success();
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to prepare the payment request", ex);
            return error(MiscUtil.getException(ex));
        }
    }

    /** Saves the prepared payment request with the PO's attachments. */
    public JSONObject save() {
        if (poPaymentRequest == null) {
            return success();
        }
        try {
            JSONObject loJSON = poPaymentRequest.save();
            if (loJSON == null || "error".equals((String) loJSON.get("result"))) {
                return loJSON == null ? error("The payment request gave no result.") : loJSON;
            }
            return success();
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to save the payment request", ex);
            return error(MiscUtil.getException(ex));
        }
    }

    // =====================================================================
    // Helpers
    // =====================================================================
    static BigDecimal money(Number fnValue) {
        if (fnValue == null) {
            return BigDecimal.ZERO;
        }
        if (fnValue instanceof BigDecimal) {
            return (BigDecimal) fnValue;
        }
        return BigDecimal.valueOf(fnValue.doubleValue());
    }

}
