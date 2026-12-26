package ph.com.guanzongroup.cas.po.validator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import ph.com.guanzongroup.appdriver.agent.MatrixAuthManager;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.appdriver.constant.EditMode;
import ph.com.guanzongroup.appdriver.iface.GValidator;
import ph.com.guanzongroup.cas.invx.InvTransCons;
import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;
import ph.com.guanzongroup.cas.po.model.Model_PO_Master;
import ph.com.guanzongroup.cas.po.status.POStatus;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.cas.po.utility.Results;
import ph.com.guanzongroup.cas.po.controller.PurchaseOrderQueries;
import ph.com.guanzongroup.cas.poqt.controller.QuotationOrders;
import ph.com.guanzongroup.cas.poqt.status.POQuotationStatus;

/**
 * Base validator for Purchase Order. Holds every Purchase Order business rule.
 *
 * <p>
 * The rules here are the General Inventory rules. Each industry validator
 * (PurchaseOrder_MC, _MP, _SP, _Appliance) extends this class and adds its own
 * rules through the protected hooks.</p>
 *
 * <p>
 * How it is organized:</p>
 * <ul>
 * <li><b>Status procedures</b> ({@link #validate()}): fixed order of checks per
 * status. A subclass cannot skip or reorder them.</li>
 * <li><b>Common rules</b> ({@code commonXxxRules}, final): apply to every
 * industry.</li>
 * <li><b>Industry rules</b> ({@code industryXxxRules}): empty by default;
 * override in the industry class.</li>
 * <li><b>Entry rules</b> (public {@code validateXxx} methods): checks the
 * controller calls while the user is editing (discounts, advance payment,
 * duplicate items, source lines, ...). They return a result and never change
 * the transaction; the controller decides what to reset.</li>
 * <li><b>Settings</b> ({@code getXxx}/{@code isXxx}): override to tune a rule
 * for one industry without rewriting it.</li>
 * </ul>
 *
 * <p>
 * Every result has a "result" key: "success" or "error" (with "message").</p>
 */
public abstract class PurchaseOrderValidator implements GValidator {

    protected static final String SOURCE_CD = InvTransCons.PURCHASE_ORDER;
    protected static final String APPROVAL_MATRIX = "PURCHASE ORDER MATRIX";
    protected static final LocalDate NULL_DATE = LocalDate.of(1900, 1, 1);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    protected GRiderCAS poGrider;
    protected String psTranStat;
    protected Model_PO_Master poMaster;
    protected final ArrayList<Model_PO_Detail> paDetail = new ArrayList<>();
    protected final ArrayList<Model_PO_Detail> paDetailRemoved = new ArrayList<>();
    protected final ArrayList<Object> paOthers = new ArrayList<>();
    protected int pnActiveAttachments = 0;
    protected MatrixAuthManager poMatrix;

    // =====================================================================
    // Wiring (GValidator + context supplied by the controller)
    // =====================================================================
    @Override
    public void setApplicationDriver(Object applicationDriver) {
        poGrider = (GRiderCAS) applicationDriver;
    }

    @Override
    public void setTransactionStatus(String transactionStatus) {
        psTranStat = transactionStatus;
    }

    @Override
    public void setMaster(Object value) {
        poMaster = (Model_PO_Master) value;
    }

    @Override
    public void setDetail(ArrayList<Object> value) {
        copyDetails(value, paDetail);
    }

    @Override
    public void setOthers(ArrayList<Object> value) {
        paOthers.clear();
        if (value != null) {
            paOthers.addAll(value);
        }
    }

    /** Detail rows removed from the PO during editing. */
    public void setRemovedDetail(ArrayList<Object> value) {
        copyDetails(value, paDetailRemoved);
    }

    /** Number of attachments that were not removed. */
    public void setActiveAttachmentCount(int count) {
        pnActiveAttachments = count;
    }

    private static void copyDetails(List<Object> faSource, List<Model_PO_Detail> faTarget) {
        faTarget.clear();
        if (faSource == null) {
            return;
        }
        for (Object loItem : faSource) {
            faTarget.add((Model_PO_Detail) loItem);
        }
    }

    // =====================================================================
    // Status procedures (fixed for all industries)
    // =====================================================================
    /**
     * Whether a PO in fsCurrent may move to fsNew (from cas-purchasing's
     * StatusChangeValidator.validatePOStatChange, same rules and messages).
     * A pending letter counts as its status ('A' = 1 ...). Only CONFIRMED,
     * POSTED, CANCELLED and VOID are restricted here.
     */
    static JSONObject validateStatusChange(String fsCurrent, String fsNew) {
        String lsCurrent = fsCurrent == null ? "" : fsCurrent.toUpperCase();
        if (lsCurrent.length() == 1 && "ABCDEFGHIJ".contains(lsCurrent)) {
            lsCurrent = String.valueOf(lsCurrent.charAt(0) - 64);
        }
        if (fsNew.equalsIgnoreCase(lsCurrent)) {
            switch (fsNew) {
                case PurchaseOrderStatus.CONFIRMED:
                    return error("Transaction was already confirmed.");
                case PurchaseOrderStatus.POSTED:
                    return error("Transaction was already posted.");
                case PurchaseOrderStatus.CANCELLED:
                    return error("Transaction was already CANCELLED.");
                case PurchaseOrderStatus.VOID:
                    return error("Transaction was already tagged VOID.");
                default:
                    return success();
            }
        }
        switch (fsNew) {
            case PurchaseOrderStatus.CONFIRMED:
                return isAnyOf(lsCurrent, PurchaseOrderStatus.OPEN, PurchaseOrderStatus.RETURNED)
                        ? success()
                        : error("Transaction confirmation failed! Please check transaction status.");
            case PurchaseOrderStatus.POSTED:
                //only a confirmed PO can be posted
                return isAnyOf(lsCurrent, PurchaseOrderStatus.CONFIRMED)
                        ? success()
                        : error("Transaction posting failed! Please check transaction status.");
            case PurchaseOrderStatus.CANCELLED:
                //also a PO still waiting for the approval matrix (APPROVED+), so the
                //approver can disapprove it (PO-BR-019); an APPROVED PO is not
                return isAnyOf(lsCurrent, PurchaseOrderStatus.CONFIRMED, PurchaseOrderStatus.RETURNED)
                        || isPendingApproval(fsCurrent)
                        ? success()
                        : error("Transaction CANCELLATION failed! Please check transaction status.");
            case PurchaseOrderStatus.VOID:
                return isAnyOf(lsCurrent, PurchaseOrderStatus.OPEN, PurchaseOrderStatus.RETURNED)
                        ? success()
                        : error("Transaction tagging to VOID failed! Please check transaction status.");
            default:
                return success();
        }
    }

    /** Whether the status is APPROVED waiting for the authorization matrix ("APPROVED+"). */
    public static boolean isPendingApproval(String fsStatus) {
        return fsStatus != null && fsStatus.equalsIgnoreCase(POStatus.APPROVED.getPendingCode());
    }

    private static boolean isAnyOf(String fsValue, String... faAllowed) {
        for (String lsAllowed : faAllowed) {
            if (lsAllowed.equalsIgnoreCase(fsValue)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public final JSONObject validate() {
        if (poGrider == null || poMaster == null || psTranStat == null) {
            return error("Validator is not initialized.");
        }

        //validate status change request
        JSONObject loJSON = validateStatusChange(poMaster.getTransactionStatus(), psTranStat);
        if (!isSuccess(loJSON)) {
            return loJSON;
        }

        try {
            switch (psTranStat) {
                case PurchaseOrderStatus.OPEN:
                    return runRules(this::commonNewRules, this::industryNewRules);
                case PurchaseOrderStatus.CONFIRMED:
                    return runRules(this::commonConfirmedRules, this::industryConfirmedRules);
                case PurchaseOrderStatus.APPROVED:
                    return validateApproved();
                case PurchaseOrderStatus.POSTED:
                    return runRules(this::commonPostedRules, this::industryPostedRules);
                case PurchaseOrderStatus.CANCELLED:
                    return runRules(this::commonCancelledRules, this::industryCancelledRules);
                case PurchaseOrderStatus.VOID:
                    return runRules(this::commonVoidRules, this::industryVoidRules);
                case PurchaseOrderStatus.RETURNED:
                    return runRules(this::commonReturnedRules, this::industryReturnedRules);
                default:
                    return success();
            }
        } catch (SQLException | GuanzonException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex);
            //never return null: the controller reads the "result" key
            return error(ex.getMessage());
        }
    }

    /** One group of rules. */
    @FunctionalInterface
    protected interface RuleStep {
        JSONObject run() throws SQLException, GuanzonException;
    }

    /** Common rules first; industry rules run only when the common rules pass. */
    private JSONObject runRules(RuleStep foCommon, RuleStep foIndustry) throws SQLException, GuanzonException {
        JSONObject loJSON = foCommon.run();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }
        loJSON = foIndustry.run();
        return loJSON != null ? loJSON : success();
    }

    /**
     * Approval: common + industry rules first, then build the authorization
     * matrix request (if any) and let the matrix manager process it.
     */
    private JSONObject validateApproved() throws SQLException, GuanzonException {
        JSONObject loJSON = commonApprovedRules();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }
        loJSON = industryApprovedRules();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }

        poMatrix = new MatrixAuthManager(poGrider, SOURCE_CD, poMaster.getTransactionNo());

        QuotationVariance loVariance = loadQuotationVariance();
        if (isApprovalAuthRequired(loVariance)) {
            String lsAuthCode = poMatrix.getAuthType(getApprovalMatrixName(), poMaster.getTranTotal().toString(), "");
            poMatrix.addAuthRequest(lsAuthCode, "", "", buildAuthRemarks());
        }

        //industry may add its own authorization requests
        addIndustryAuthRequests(poMatrix, loVariance);

        if (!poMatrix.hasAuthRequest()) {
            return success();
        }

        loJSON = poMatrix.processAuth();
        return loJSON != null ? loJSON : error("Unable to process authorization request.");
    }

    // =====================================================================
    // Common status rules (General Inventory) - apply to every industry
    // =====================================================================
    protected final JSONObject commonNewRules() throws SQLException {
        JSONObject loJSON = validateHeaderKeys();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }

        loJSON = validateLineNetTotal();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }

        if (isEmpty(poMaster.getSupplierID())) {
            return error("Invalid Supplier.");
        }

        LocalDate ldTransact = toLocalDate(poMaster.getTransactionDate());
        if (ldTransact == null || NULL_DATE.equals(ldTransact)) {
            return error("Invalid Transaction Date.");
        }

        LocalDate ldServer = toLocalDate(poGrider.getServerDate());
        if (ldTransact.isAfter(ldServer)) {
            return error("Future transaction dates are not allowed.");
        }

        int lnMaxYears = getMaxBackdateYears();
        if (ldTransact.isBefore(ldServer.minusYears(lnMaxYears))) {
            return error("Backdated transactions beyond " + lnMaxYears + " year(s) are not allowed.");
        }

        if (isEmpty(poMaster.getDestinationID())) {
            return error("Destination is not set.");
        }

        LocalDate ldExpected = toLocalDate(poMaster.getExpectedDate());
        if (ldExpected == null) {
            return error("Invalid Expected Delivery Date.");
        }
        if (NULL_DATE.equals(ldExpected)) {
            return error("Invalid Expected Delivery Transaction Date.");
        }
        if (ldExpected.isBefore(ldTransact)) {
            return error("The expected date cannot be earlier than the transaction date.");
        }

        if (isEmpty(poMaster.getTermCode())) {
            return error("Invalid Term.");
        }

        if (poMaster.getEditMode() == EditMode.ADDNEW
                && isReferenceRequiredForBackdate()
                && ldTransact.isBefore(ldServer)
                && isEmpty(poMaster.getReference())) {
            return error("A reference number is required for backdated transactions.");
        }

        return success();
    }

    protected final JSONObject commonConfirmedRules() throws SQLException {
        //POs saved before these rules may still be blank or negative
        JSONObject loJSON = validateHeaderKeys();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }
        loJSON = validateLineNetTotal();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }

        //above the limit, confirmation requires at least one attachment
        if (money(poMaster.getTranTotal()).compareTo(money(getAttachmentRequiredAmount())) > 0 && pnActiveAttachments <= 0) {
            return error("Transaction attachment cannot be empty.");
        }
        return success();
    }

    /** Add rules here that every industry must pass before approval. */
    protected final JSONObject commonApprovedRules() throws SQLException {
        return success();
    }

    protected final JSONObject commonPostedRules() throws SQLException {
        return success();
    }

    protected final JSONObject commonCancelledRules() throws SQLException {
        return success();
    }

    protected final JSONObject commonVoidRules() throws SQLException {
        return success();
    }

    protected final JSONObject commonReturnedRules() throws SQLException {
        if (PurchaseOrderStatus.RETURNED.equals(poMaster.getTransactionStatus())) {
            return error("Transaction was already returned.");
        }
        return success();
    }

    // =====================================================================
    // Industry status rules (override in the industry class)
    // =====================================================================
    protected JSONObject industryNewRules() throws SQLException, GuanzonException {
        return success();
    }

    protected JSONObject industryConfirmedRules() throws SQLException, GuanzonException {
        return success();
    }

    protected JSONObject industryApprovedRules() throws SQLException, GuanzonException {
        return success();
    }

    protected JSONObject industryPostedRules() throws SQLException, GuanzonException {
        return success();
    }

    protected JSONObject industryCancelledRules() throws SQLException, GuanzonException {
        return success();
    }

    protected JSONObject industryVoidRules() throws SQLException, GuanzonException {
        return success();
    }

    protected JSONObject industryReturnedRules() throws SQLException, GuanzonException {
        return success();
    }

    /**
     * Extra authorization requests for approval (e.g. a separate matrix for an
     * industry). Default: none.
     */
    protected void addIndustryAuthRequests(MatrixAuthManager foMatrix, QuotationVariance foVariance)
            throws SQLException, GuanzonException {
    }

    // =====================================================================
    // Entry rules: source lines (stock request / PO quotation)
    // =====================================================================
    /**
     * Checks every detail line against its source document for the status set
     * with setTransactionStatus(). Called by the controller before it updates
     * the stock requests and quotations.
     */
    public JSONObject validateSourceLines() throws SQLException, GuanzonException, CloneNotSupportedException {
        for (Model_PO_Detail loDetail : paDetail) {
            if (isEmpty(loDetail.getSouceNo())) {
                continue;
            }

            //quotation lines are checked per quotation below (WI-0023 slice 4)
            JSONObject loJSON = PurchaseOrderStatus.SourceCode.STOCKREQUEST.equals(loDetail.getSouceCode())
                    ? validateStockRequestLine(loDetail) : success();
            if (!isSuccess(loJSON)) {
                return loJSON;
            }
        }

        JSONObject loQuotations = validateQuotationLines();
        if (!isSuccess(loQuotations)) {
            return loQuotations;
        }

        //industry may add more source-line checks
        JSONObject loJSON = industrySourceLineRules();
        return loJSON != null ? loJSON : success();
    }

    /** Industry source-line checks. Default: none. */
    protected JSONObject industrySourceLineRules() throws SQLException, GuanzonException {
        return success();
    }

    protected JSONObject validateStockRequestLine(Model_PO_Detail foDetail)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        double lnApproved = foDetail.InvStockRequestDetail().getApproved();

        //remaining = nApproved - (nCancelld + nIssueQty + quantity ordered by OTHER POs).
        //This PO's own order is left out: once confirmed it is already in the
        //request's ordered quantity, and must not block its own approval or edit.
        if (PurchaseOrderStatus.CONFIRMED.equals(psTranStat)
                || PurchaseOrderStatus.APPROVED.equals(psTranStat)) {
            double lnRemaining = lnApproved
                    - (foDetail.InvStockRequestDetail().getCancelled()
                    + foDetail.InvStockRequestDetail().getIssued()
                    + getOrderedByOtherPOs(foDetail));
            if (lnRemaining <= 0.00) {
                return error("Discrepancy: Stock requests related to this order number have already been processed.");
            }
        }

        if (num(foDetail.getQuantity()) > lnApproved) {
            return error("Discrepancy: Order Quantity cannot greater than request quantity, please enter valid order quantity.");
        }

        if (PurchaseOrderStatus.RETURNED.equals(poMaster.getTransactionStatus()) && lnApproved == 0) {
            return error("All stock requests related to this order number have already been processed.");
        }

        return success();
    }

    /**
     * Quantity of this stock request item ordered by other confirmed/approved
     * Purchase Orders (this PO excluded).
     */
    protected double getOrderedByOtherPOs(Model_PO_Detail foDetail) throws SQLException {
        String lsSQL = PurchaseOrderQueries.orderedQuantity(foDetail.getSouceNo(), foDetail.getStockID(),
                PurchaseOrderStatus.SourceCode.STOCKREQUEST, poMaster.getTransactionNo());
        ResultSet loRS = poGrider.executeQuery(lsSQL);
        if (loRS == null) {
            throw new SQLException("Unable to check the ordered quantity of the stock request.");
        }
        try {
            return loRS.next() ? loRS.getDouble("nQuantity") : 0.00;
        } finally {
            loRS.close();
        }
    }

    /**
     * WI-0023 slice 4 (SQ-BR-025, SQ-BR-026): this PO's lines of each
     * quotation, for every status but CANCELLED and VOID (they only release
     * what was ordered):
     * <ul>
     * <li>the quotation is Selected (2), or Posted (5, fully ordered);</li>
     * <li>CONFIRMED: it has not expired;</li>
     * <li>each item is an awarded item of it, and the PO's quantity is no more
     * than the awarded quantity less what other POs (not cancelled or void)
     * ordered.</li>
     * </ul>
     */
    protected JSONObject validateQuotationLines() throws SQLException {
        if (PurchaseOrderStatus.CANCELLED.equals(psTranStat) || PurchaseOrderStatus.VOID.equals(psTranStat)) {
            return success();
        }
        java.util.Map<String, java.util.Map<String, Double>> laOrdered = new java.util.LinkedHashMap<>();
        for (Model_PO_Detail loDetail : paDetail) {
            if (!PurchaseOrderStatus.SourceCode.POQUOTATION.equals(loDetail.getSouceCode()) || isEmpty(loDetail.getSouceNo())) {
                continue;
            }
            laOrdered.computeIfAbsent(loDetail.getSouceNo(), k -> new java.util.LinkedHashMap<>())
                    .merge(loDetail.getStockID() == null ? "" : loDetail.getStockID().trim(), num(loDetail.getQuantity()), Double::sum);
        }

        for (java.util.Map.Entry<String, java.util.Map<String, Double>> loQuotation : laOrdered.entrySet()) {
            String lsQuotationNo = loQuotation.getKey();
            ResultSet loRS = poGrider.executeQuery("SELECT cTranStat, dValidity FROM PO_Quotation_Master"
                    + " WHERE sTransNox = " + SQLUtil.toSQL(lsQuotationNo));
            if (loRS == null) {
                throw new SQLException("Unable to check quotation " + lsQuotationNo + ".");
            }
            String lsStatus;
            Date ldValidity;
            try {
                if (!loRS.next()) {
                    return error("Quotation " + lsQuotationNo + " was not found.");
                }
                lsStatus = loRS.getString("cTranStat");
                ldValidity = loRS.getDate("dValidity");
            } finally {
                loRS.close();
            }
            if (!POQuotationStatus.APPROVED.equals(lsStatus) && !POQuotationStatus.POSTED.equals(lsStatus)) {
                return error("Quotation " + lsQuotationNo + " is no longer selected, so it cannot be ordered.");
            }
            if (PurchaseOrderStatus.CONFIRMED.equals(psTranStat) && isQuotationExpired(ldValidity)) {
                return error("Quotation " + lsQuotationNo + " has expired and can no longer be ordered.");
            }

            QuotationOrders loOrders = loadQuotationOrders(lsQuotationNo);
            for (java.util.Map.Entry<String, Double> loItem : loQuotation.getValue().entrySet()) {
                String lsItem = itemLabel(loOrders, loItem.getKey());
                if (!loOrders.isAwarded(loItem.getKey())) {
                    return error(lsItem + " is not an awarded item of quotation " + lsQuotationNo + ".");
                }
                double lnRemaining = loOrders.getRemaining(loItem.getKey());
                if (loItem.getValue() > lnRemaining + 0.00001) {
                    return error("The quantity of " + lsItem + " (" + plain(loItem.getValue())
                            + ") is more than what is left to order on quotation " + lsQuotationNo
                            + " (" + plain(lnRemaining) + ").");
                }
            }
        }
        return success();
    }

    /** What other POs (not cancelled or void, this PO left out) ordered from the quotation. */
    protected QuotationOrders loadQuotationOrders(String fsQuotationNo) throws SQLException {
        return QuotationOrders.load(poGrider, fsQuotationNo, poMaster.getTransactionNo());
    }

    /** SQ-BR-025: the validity date is before the server date. */
    private boolean isQuotationExpired(Date fdValidity) throws SQLException {
        java.text.SimpleDateFormat loFormat = new java.text.SimpleDateFormat("yyyy-MM-dd");
        return fdValidity == null || loFormat.format(fdValidity).compareTo(loFormat.format(poGrider.getServerDate())) < 0;
    }

    private static String itemLabel(QuotationOrders foOrders, String fsStockId) {
        for (QuotationOrders.Line loLine : foOrders.getLines()) {
            if (loLine.getStockId().equals(fsStockId) && !loLine.getDescription().isEmpty()) {
                return loLine.getDescription();
            }
        }
        return fsStockId;
    }

    private static String plain(double fnValue) {
        return BigDecimal.valueOf(fnValue).stripTrailingZeros().toPlainString();
    }

    /**
     * A PO Quotation may feed only one confirmed/approved Purchase Order.
     * Returns success when no other PO uses the quotation.
     *
     * <p>
     * NOTE: no longer used by cas-po since WI-0023 slice 4 (a quotation may
     * feed several POs, up to what was awarded); kept because it is public.</p>
     */
    public JSONObject validateQuotationNotOrdered(String fsQuotationNo) throws SQLException {
        String lsSQL = "SELECT b.sSourceNo"
                + " FROM PO_Master a"
                + " LEFT JOIN PO_Detail b ON a.sTransNox = b.sTransNox"
                + " WHERE b.sSourceNo = " + SQLUtil.toSQL(fsQuotationNo)
                + " AND b.sSourceCd = " + SQLUtil.toSQL(PurchaseOrderStatus.SourceCode.POQUOTATION)
                + " AND ( a.cTranStat = " + SQLUtil.toSQL(PurchaseOrderStatus.CONFIRMED)
                + "     OR a.cTranStat = " + SQLUtil.toSQL(PurchaseOrderStatus.APPROVED) + " )"
                + " AND a.sTransNox <> " + SQLUtil.toSQL(poMaster.getTransactionNo())
                + " LIMIT 1";

        if (hasRow(lsSQL)) {
            return error("Selected PO Quotation already have an existing Purchase Order.");
        }
        JSONObject loJSON = success();
        loJSON.put("message", "No Record Found.");
        return loJSON;
    }

    // =====================================================================
    // Entry rules: detail grid
    // =====================================================================
    /** A new row may be added only when the last row has an item. */
    public JSONObject validateCanAddDetail() {
        if (!paDetail.isEmpty() && isEmpty(paDetail.get(paDetail.size() - 1).getStockID())) {
            return error("Last row has empty item.");
        }
        return success();
    }

    /**
     * The same item may appear only once among lines that were not pulled
     * from a source document.
     *
     * @param fnRow row being edited (skipped)
     * @param fsStockId item being placed on the row
     * @param fsItemLabel text shown in the message, e.g. "Barcode: XYZ"
     */
    public JSONObject validateUniqueItem(int fnRow, String fsStockId, String fsItemLabel) {
        for (int lnRow = 0; lnRow < paDetail.size(); lnRow++) {
            if (lnRow == fnRow) {
                continue;
            }
            Model_PO_Detail loDetail = paDetail.get(lnRow);
            if (isEmpty(loDetail.getSouceNo()) && Objects.equals(fsStockId, loDetail.getStockID())) {
                JSONObject loJSON = error(fsItemLabel + " already exist in table at row " + (lnRow + 1) + ".");
                loJSON.put("tableRow", lnRow);
                return loJSON;
            }
        }
        return success();
    }

    /**
     * Quantity check over the item lines. Same result shape as the old
     * isDetailHasZeroQty(): "tableRow" and, on error, "warning" ("true" when
     * every line is zero).
     */
    public JSONObject validateQuantities() {
        int lnZeroRow = -1;
        boolean lbHasNonZero = false;
        boolean lbHasZero = false;
        int lnLastRow = paDetail.size() - 1;

        for (int lnRow = 0; lnRow <= lnLastRow; lnRow++) {
            Model_PO_Detail loDetail = paDetail.get(lnRow);
            if (isEmpty(loDetail.getStockID())) {
                continue;
            }
            if (num(loDetail.getQuantity()) == 0.00) {
                lbHasZero = true;
                if (lnZeroRow == -1) {
                    lnZeroRow = lnRow;
                }
            } else {
                lbHasNonZero = true;
            }
        }

        JSONObject loJSON;
        if (!lbHasNonZero && lbHasZero) {
            loJSON = error("All items have zero quantity. Please enter a valid quantity.");
            loJSON.put("tableRow", lnZeroRow);
            loJSON.put("warning", "true");
        } else if (lbHasZero) {
            loJSON = error("Some items have zero quantity. Please review.");
            loJSON.put("tableRow", lnZeroRow);
            loJSON.put("warning", "false");
        } else {
            loJSON = success();
            loJSON.put("message", "All items have valid quantities.");
            loJSON.put("tableRow", lnLastRow);
        }
        return loJSON;
    }

    /** Adding fnLineAmount to the current net total must stay below the cap. */
    public JSONObject validateNetTotalWithLine(double fnLineAmount) {
        BigDecimal ldNetTotal = money(poMaster.getNetTotal()).add(money(fnLineAmount));
        if (ldNetTotal.compareTo(money(getMaxNetTotal())) >= 0) {
            return error("The net total exceeds the maximum allowed amount. Please reduce the value and try again.");
        }
        return success();
    }

    // =====================================================================
    // Entry rules: discounts and advance payment (money in BigDecimal)
    // =====================================================================
    public JSONObject validateDiscountRate(double fnRate) {
        if (money(poMaster.getTranTotal()).signum() == 0) {
            return error("You're not allowed to enter discount rate, no detail amount entered.");
        }
        if (fnRate < 0.0000 || fnRate > 100.0000) {
            return error("Invalid Discount Rate.  Must be between 0.00 and 100.00");
        }
        return success();
    }

    public JSONObject validateDiscountAmount(double fnAmount) {
        BigDecimal ldAmount = money(fnAmount);
        if (ldAmount.compareTo(money(getMaxDiscountAmount())) >= 0) {
            return error("Discount amount must not exceed " + String.format("%,.2f", getMaxDiscountAmount()) + ".");
        }
        BigDecimal ldTotal = money(poMaster.getTranTotal());
        BigDecimal ldAfterRate = ldTotal.subtract(percentOf(ldTotal, money(poMaster.getDiscount())));
        if (ldAfterRate.signum() == 0) {
            return error("You're not allowed to enter discount amount, no amount entered.");
        }
        if (ldAmount.signum() < 0 || ldAmount.compareTo(ldAfterRate) > 0) {
            return error("Invalid Discount Amount");
        }
        return success();
    }

    /** Net total after a discount change must not be negative. */
    public JSONObject validateNetTotal() {
        if (money(poMaster.getNetTotal()).signum() < 0) {
            return error("Invalid Total Transaction Amount");
        }
        return success();
    }

    /**
     * The PO's keys must be set (PO user test MC-26: POs were saved with no
     * company when the company was not picked). Shared by save and confirm.
     */
    public JSONObject validateHeaderKeys() {
        if (isEmpty(poMaster.getIndustryID())) {
            return error("Industry is not set.");
        }
        if (isEmpty(poMaster.getCategoryCode())) {
            return error("Category is not set.");
        }
        if (isEmpty(poMaster.getInventoryTypeCode())) {
            return error("Inventory type is not set. Please check the category setup.");
        }
        if (isEmpty(poMaster.getCompanyID())) {
            return error("Company is not set.");
        }
        if (isEmpty(poMaster.getBranchCode())) {
            return error("Branch is not set.");
        }
        return success();
    }

    /**
     * The lines less the discount rate and discount amount must not be
     * negative; computed from the lines, so a total that was not refreshed
     * after a line change cannot hide it (PO user test MC-34).
     */
    public JSONObject validateLineNetTotal() {
        BigDecimal ldLines = BigDecimal.ZERO;
        for (Model_PO_Detail loDetail : paDetail) {
            BigDecimal ldQuantity = money(loDetail.getQuantity());
            BigDecimal ldPrice = money(loDetail.getUnitPrice());
            //a line with no quantity or no price is reported by the line rules
            if (ldQuantity.signum() > 0 && ldPrice.signum() > 0) {
                ldLines = ldLines.add(ldQuantity.multiply(ldPrice));
            }
        }
        BigDecimal ldNet = ldLines.subtract(percentOf(ldLines, money(poMaster.getDiscount())))
                .subtract(money(poMaster.getAdditionalDiscount()));
        if (ldNet.signum() < 0) {
            return error("The net total cannot be negative. Please check the discounts.");
        }
        return success();
    }

    /** Transaction total less discount rate and discount amount. */
    protected BigDecimal getAmountAfterDiscounts() {
        BigDecimal ldTotal = money(poMaster.getTranTotal());
        return ldTotal.subtract(percentOf(ldTotal, money(poMaster.getDiscount())))
                .subtract(money(poMaster.getAdditionalDiscount()));
    }

    // =====================================================================
    // Entry rules: returned PO edit
    // =====================================================================
    /**
     * Saving a RETURNED PO requires at least one change compared with the
     * saved record.
     */
    public JSONObject validateReturnedEdit(Model_PO_Master foSaved, List<Model_PO_Detail> faSavedDetail) {
        List<SavedLine> laLines = new ArrayList<>();
        for (Model_PO_Detail loDetail : faSavedDetail) {
            laLines.add(new SavedLine(loDetail.getStockID(), num(loDetail.getQuantity())));
        }
        return validateReturnedEditLines(foSaved, laLines);
    }

    /** Same check, with the saved lines read straight from the database. */
    public JSONObject validateReturnedEditLines(Model_PO_Master foSaved, List<SavedLine> faSavedLines) {
        boolean lbSame = faSavedLines.size() == paDetail.size()
                && Objects.equals(foSaved.getTransactionDate(), poMaster.getTransactionDate())
                && Objects.equals(foSaved.getSupplierID(), poMaster.getSupplierID())
                && Objects.equals(foSaved.getDestinationID(), poMaster.getDestinationID())
                && Objects.equals(foSaved.getTermCode(), poMaster.getTermCode())
                && sameMoney(foSaved.getDiscount(), poMaster.getDiscount())
                && sameMoney(foSaved.getAdditionalDiscount(), poMaster.getAdditionalDiscount())
                && sameMoney(foSaved.getTranTotal(), poMaster.getTranTotal())
                && Objects.equals(foSaved.getRemarks(), poMaster.getRemarks());

        if (lbSame && foSaved.getWithAdvPaym()) {
            lbSame = sameMoney(foSaved.getDownPaymentRatesPercentage(), poMaster.getDownPaymentRatesPercentage())
                    && sameMoney(foSaved.getDownPaymentRatesAmount(), poMaster.getDownPaymentRatesAmount());
        }

        for (int lnRow = 0; lbSame && lnRow < faSavedLines.size(); lnRow++) {
            lbSame = Objects.equals(faSavedLines.get(lnRow).getStockId(), paDetail.get(lnRow).getStockID())
                    && faSavedLines.get(lnRow).getQuantity() == num(paDetail.get(lnRow).getQuantity());
        }

        return lbSame ? error("No update has been made.") : success();
    }

    /** A saved detail line (item and quantity), in entry order. */
    public static final class SavedLine {

        private final String psStockId;
        private final double pnQuantity;

        public SavedLine(String fsStockId, double fnQuantity) {
            psStockId = fsStockId;
            pnQuantity = fnQuantity;
        }

        public String getStockId() {
            return psStockId;
        }

        public double getQuantity() {
            return pnQuantity;
        }
    }

    // =====================================================================
    // Settings (override to tune a rule for one industry)
    // =====================================================================
    /** How far back a transaction date may go. */
    protected int getMaxBackdateYears() {
        return 1;
    }

    /** Whether a new backdated PO must carry a reference number. */
    protected boolean isReferenceRequiredForBackdate() {
        return true;
    }

    /** Above this total, confirmation requires at least one attachment. */
    protected double getAttachmentRequiredAmount() {
        return 100000.0000;
    }

    /** Discount amount must be below this. */
    protected double getMaxDiscountAmount() {
        return 1000000.0000;
    }

    /** Net total must be below this. */
    protected double getMaxNetTotal() {
        return 100000000.0000;
    }

    /** Allowed absolute % difference between PO and quotation quantity. */
    protected double getQuantityTolerancePct() {
        return 0.0000;
    }

    /** Allowed absolute % difference between PO and quotation unit price. */
    protected double getPriceTolerancePct() {
        return 0.0000;
    }

    /** Matrix name used to look up the authorization type. */
    protected String getApprovalMatrixName() {
        return APPROVAL_MATRIX;
    }

    /**
     * Default rule: authorization is required when any line has no matching
     * quotation line, or when quantity or price differs from the quotation by
     * more than the tolerance.
     */
    protected boolean isApprovalAuthRequired(QuotationVariance foVariance) {
        if (!foVariance.isFullyQuoted()) {
            return true;
        }
        return foVariance.nMaxQtyDiffPct > getQuantityTolerancePct()
                || foVariance.nMaxPriceDiffPct > getPriceTolerancePct();
    }

    /** Remarks attached to the authorization request. */
    protected String buildAuthRemarks() {
        return poMaster.getBranchCode()
                + "/" + poMaster.getTransactionNo()
                + ";" + SQLUtil.dateFormat(poMaster.getTransactionDate(), "yyyy-MM-dd")
                + ";" + poMaster.getTranTotal().toString()
                + ";" + Objects.toString(poMaster.getRemarks(), "");
    }

    // =====================================================================
    // PO vs quotation comparison
    // =====================================================================
    /** Summary of how the PO lines differ from their source quotation. */
    protected static class QuotationVariance {

        /** Number of PO lines checked. */
        public int nRecords;
        /** Lines with no matching quotation line. */
        public int nUnquoted;
        /** Largest absolute % quantity difference among quoted lines. */
        public double nMaxQtyDiffPct;
        /** Largest absolute % unit price difference among quoted lines. */
        public double nMaxPriceDiffPct;
        /** % difference between quotation total and PO total (first quoted line). */
        public double nTotalDiffPct;

        public boolean isFullyQuoted() {
            return nRecords > 0 && nUnquoted == 0;
        }
    }

    protected final QuotationVariance loadQuotationVariance() throws SQLException {
        String lsSQL = "SELECT"
                + "  c.sStockIDx"
                + ", d.sTransNox sQuoteNox"
                + ", ((IFNULL(b.nTranTotl, 0) - IFNULL(a.nTranTotl, 0)) / NULLIF(b.nTranTotl, 0) * 100) AS nTotlDiff"
                + ", ((IFNULL(d.nQuantity, 0) - IFNULL(c.nQuantity, 0)) / NULLIF(d.nQuantity, 0) * 100) AS nQtyxDiff"
                + ", ((IFNULL(d.nUnitPrce, 0) - IFNULL(c.nUnitPrce, 0)) / NULLIF(d.nUnitPrce, 0) * 100) AS nPrceDiff"
                + " FROM PO_Master a"
                + " LEFT JOIN PO_Detail c ON a.sTransNox = c.sTransNox"
                + " LEFT JOIN PO_Quotation_Detail d ON c.sSourceNo = d.sTransNox"
                + "     AND c.sStockIDx = d.sStockIDx"
                + "     AND c.sSourceCd = " + SQLUtil.toSQL(PurchaseOrderStatus.SourceCode.POQUOTATION)
                + " LEFT JOIN PO_Quotation_Master b ON d.sTransNox = b.sTransNox"
                + " WHERE a.sTransNox = " + SQLUtil.toSQL(poMaster.getTransactionNo());

        ResultSet loRS = poGrider.executeQuery(lsSQL);
        if (loRS == null) {
            throw new SQLException("Unable to load quotation comparison for " + poMaster.getTransactionNo() + ".");
        }

        QuotationVariance loVariance = new QuotationVariance();
        boolean lbTotalSet = false;
        try {
            while (loRS.next()) {
                loVariance.nRecords++;

                if (loRS.getString("sQuoteNox") == null) {
                    loVariance.nUnquoted++;
                    continue;
                }

                if (!lbTotalSet) {
                    loVariance.nTotalDiffPct = loRS.getDouble("nTotlDiff");
                    lbTotalSet = true;
                }

                //absolute value: any difference, higher or lower, counts
                loVariance.nMaxQtyDiffPct = Math.max(loVariance.nMaxQtyDiffPct, Math.abs(loRS.getDouble("nQtyxDiff")));
                loVariance.nMaxPriceDiffPct = Math.max(loVariance.nMaxPriceDiffPct, Math.abs(loRS.getDouble("nPrceDiff")));
            }
        } finally {
            loRS.close();
        }
        return loVariance;
    }

    // =====================================================================
    // Helpers
    // =====================================================================
    protected static JSONObject success() {
        return Results.success();
    }

    protected static JSONObject error(String fsMessage) {
        return Results.error(fsMessage);
    }

    public static boolean isSuccess(JSONObject foJSON) {
        return Results.isSuccess(foJSON);
    }

    protected static boolean isEmpty(String fsValue) {
        return fsValue == null || fsValue.trim().isEmpty();
    }

    protected static double num(Number fnValue) {
        return fnValue == null ? 0.0000 : fnValue.doubleValue();
    }

    /** Money as BigDecimal (exact comparisons; null is zero). */
    protected static BigDecimal money(Number fnValue) {
        if (fnValue == null) {
            return BigDecimal.ZERO;
        }
        if (fnValue instanceof BigDecimal) {
            return (BigDecimal) fnValue;
        }
        return BigDecimal.valueOf(fnValue.doubleValue());
    }

    protected static BigDecimal money(double fnValue) {
        return BigDecimal.valueOf(fnValue);
    }

    /** fdAmount x fdPercent / 100, rounded to 4 decimals. */
    protected static BigDecimal percentOf(BigDecimal fdAmount, BigDecimal fdPercent) {
        return fdAmount.multiply(fdPercent).divide(HUNDRED, 4, RoundingMode.HALF_UP);
    }

    protected static boolean sameMoney(Number fnLeft, Number fnRight) {
        return money(fnLeft).compareTo(money(fnRight)) == 0;
    }

    protected static LocalDate toLocalDate(Date fdValue) {
        return fdValue == null ? null : new java.sql.Date(fdValue.getTime()).toLocalDate();
    }

    protected boolean hasRow(String fsSQL) throws SQLException {
        ResultSet loRS = poGrider.executeQuery(fsSQL);
        if (loRS == null) {
            throw new SQLException("Query execution failed.");
        }
        try {
            return loRS.next();
        } finally {
            loRS.close();
        }
    }

    /** Details passed through setDetail(). */
    protected ArrayList<Model_PO_Detail> getDetails() {
        return paDetail;
    }

    /** Removed details passed through setRemovedDetail(). */
    protected ArrayList<Model_PO_Detail> getRemovedDetails() {
        return paDetailRemoved;
    }
}
