package ph.com.guanzongroup.cas.po.hook;

import java.util.Date;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import org.json.simple.JSONObject;

/**
 * Writes the payment request (PRF) of a PO's advance payment, so cas-po does
 * not depend on cas-cashflow (where PaymentRequest still lives).
 *
 * <p>
 * cas-app implements this with cas-cashflow's PaymentRequest and registers it
 * in {@code META-INF/services/ph.com.guanzongroup.cas.po.hook.PaymentRequestWriter};
 * cas-po finds it with ServiceLoader ({@link PaymentRequestWriters}). When
 * PaymentRequest moves to a new module, only the implementation changes.</p>
 */
public interface PaymentRequestWriter {

    /**
     * Builds the payment request (not saved yet), before the PO approval's
     * database transaction. Throw or return a request whose save gives an
     * error to stop the approval.
     */
    PreparedRequest prepare(GRiderCAS foApp, AdvancePayment foPayment) throws Exception;

    /** A payment request built by {@link #prepare}. */
    interface PreparedRequest {

        /**
         * Saves it with the PO's attachments, inside the approval's database
         * transaction (as a child: no commit of its own). Return
         * {"result":"success"} or an error with "message".
         */
        JSONObject save() throws Exception;
    }

    /** What the payment request is made of (one detail line: the advance). */
    final class AdvancePayment {

        private final Date transactionDate;
        private final String branchCode;
        private final String departmentId;
        private final String remarks;
        private final String industryId;
        private final String companyId;
        private final String sourceCode;
        private final String orderNo;
        private final String payeeId;
        private final double amount;
        private final String status;

        public AdvancePayment(Date fdTransactionDate, String fsBranchCode, String fsDepartmentId, String fsRemarks,
                String fsIndustryId, String fsCompanyId, String fsSourceCode, String fsOrderNo, String fsPayeeId,
                double fnAmount, String fsStatus) {
            transactionDate = fdTransactionDate;
            branchCode = fsBranchCode;
            departmentId = fsDepartmentId;
            remarks = fsRemarks;
            industryId = fsIndustryId;
            companyId = fsCompanyId;
            sourceCode = fsSourceCode;
            orderNo = fsOrderNo;
            payeeId = fsPayeeId;
            amount = fnAmount;
            status = fsStatus;
        }

        /** The PO's transaction date. */
        public Date getTransactionDate() {
            return transactionDate;
        }

        /** The PO's destination branch. */
        public String getBranchCode() {
            return branchCode;
        }

        /** The user's department (main office / warehouse only); null when not set. */
        public String getDepartmentId() {
            return departmentId;
        }

        /** The PO's remarks (also the detail line's remarks). */
        public String getRemarks() {
            return remarks;
        }

        public String getIndustryId() {
            return industryId;
        }

        public String getCompanyId() {
            return companyId;
        }

        /** The PO's source code (sSourceCd of the payment request). */
        public String getSourceCode() {
            return sourceCode;
        }

        /** The PO's transaction number (source number; its attachments are copied). */
        public String getOrderNo() {
            return orderNo;
        }

        /** The supplier's payee (empty when the supplier has none). */
        public String getPayeeId() {
            return payeeId;
        }

        /** The advance: PO net total x rate% + fixed amount. */
        public double getAmount() {
            return amount;
        }

        /** The payment request's status (as before: confirmed). */
        public String getStatus() {
            return status;
        }
    }
}
