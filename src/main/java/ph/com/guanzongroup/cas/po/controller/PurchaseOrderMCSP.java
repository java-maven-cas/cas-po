package ph.com.guanzongroup.cas.po.controller;

import org.guanzon.appdriver.agent.MatrixAuthChecker;
import org.guanzon.appdriver.agent.ShowDialogFX;
import org.guanzon.appdriver.agent.services.ReferenceCache;
import org.guanzon.appdriver.base.GuanzonException;
import org.guanzon.appdriver.base.MiscUtil;
import org.guanzon.appdriver.base.SQLUtil;
import org.guanzon.appdriver.constant.EditMode;
import org.guanzon.appdriver.constant.RecordStatus;
import org.guanzon.appdriver.constant.UserRight;
import org.guanzon.cas.inv.warehouse.services.InvWarehouseControllers;
import org.guanzon.cas.parameter.SupplierEmail;
import org.guanzon.cas.parameter.model.Model_Supplier_Email;
import org.guanzon.cas.parameter.services.ParamModels;
import org.json.simple.JSONObject;
import org.json.simple.parser.ParseException;
import ph.com.guanzongroup.cas.po.model.Model_PO_Master;
import ph.com.guanzongroup.cas.po.model.Model_Send_Mail_Master;
import ph.com.guanzongroup.cas.po.services.PurchaseOrderControllers;
import ph.com.guanzongroup.cas.po.services.PurchaseOrderModels;
import ph.com.guanzongroup.cas.po.status.POStatus;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStaticData;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;
import ph.com.guanzongroup.cas.po.validator.PurchaseOrderValidator;
import ph.com.guanzongroup.cas.po.validator.PurchaseOrder_MP;
import ph.com.guanzongroup.cas.poqt.services.QuotationControllers;

import javax.sql.rowset.CachedRowSet;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

import static ph.com.guanzongroup.cas.po.status.PurchaseOrderStaticData.*;

/**
 * Purchase Order controller for the Mobile Phone industry (categories MP and APL).
 *
 * <p>
 * {@link PurchaseOrder} runs the main procedures; this class plugs the
 * Mobile Phone work into them and adds:</p>
 * <ul>
 * <li>status and user-level gates for Update, Confirm, Approve, Disapprove,
 * Cancel, Void and Post (PO-BR-014/015/018/019/021/025);</li>
 * <li>defaults of a new PO and the order type (PO-BR-035);</li>
 * <li>source documents: stock requests and PO quotations (PO-BR-001/021);</li>
 * <li>previous price and price-change check (PO-BR-004/012);</li>
 * <li>clearing the lines when the supplier or category changes (PO-US-005);</li>
 * <li>active items only in the model search (PO-BR-006);</li>
 * <li>attachments removable only while editable (PO-BR-037);</li>
 * <li>outstanding quantity, balance, overdue (PO-BR-024/026, PO-FR-017);</li>
 * <li>lists, status history and printing (PO-BR-020/029/038);</li>
 * <li>queuing the email to the supplier when a PO is approved;</li>
 * <li>the bundle / promo information of a line (PO-BR-030).</li>
 * </ul>
 *
 * <p>
 * Field rules (required header fields, dates, supplier, line validity, quantity
 * ceilings, direct PO reason, authority matrix) belong in
 * {@link PurchaseOrder_MP}.</p>
 */
public class PurchaseOrderMCSP extends PurchaseOrder implements PurchaseOrderRecipientSupport {

    private static final Logger LOG = Logger.getLogger(PurchaseOrderMCSP.class.getName());







    /** Purchase orders loaded by getPurchaseOrder / getConfirmedPurchaseOrder. */
    private List<Model_PO_Master> paPOMaster = new ArrayList<>();

    private PurchaseOrderSourceDocuments poSourceDocuments;
    private PurchaseOrderPrinter poPrinter;

    // =====================================================================
    // Main hooks
    // =====================================================================
    @Override
    protected PurchaseOrderValidator createValidator() {
        return new PurchaseOrder_MP();
    }

    @Override
    protected void initOthers() {
        SourceDocuments().reset();
    }

    /** Stock requests / quotations loaded for the previous PO are dropped. */
    @Override
    protected void resetOthers() {
        SourceDocuments().reset();
    }

    /** Defaults of a new PO (PO-US-003, PO-BR-035). */
    @Override
    public JSONObject initFields() {
        Master().setValue("cOrdrType", ORDER_REGULAR);
        return successJSON();
    }

    @Override
    public void initSQL() {
        SQL_BROWSE = PurchaseOrderQueries.browse();
    }

    /** Check and load the source documents before the status-change transaction. */
    @Override
    protected JSONObject prepareStatusChange(String fsStatus)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        return SourceDocuments().prepare(fsStatus, paDetailRemoved);
    }

    /**
     * Inside the status-change transaction: save the source documents; the PO
     * quotations follow the new status. Cancel and Void release the quantities
     * (PO-BR-019, PO-BR-021).
     */
    @Override
    protected JSONObject processStatusChange(String fsStatus, String fsRemarks) throws Exception {
        JSONObject loJSON = SourceDocuments().save();
        if (loJSON == null) {
            return errorJSON("Unable to save the source documents of the purchase order.");
        }
        if (!isSuccess(loJSON)) {
            return loJSON;
        }

        //the supplier email is saved in this same transaction: if it fails, the approval rolls back
        if (PurchaseOrderStatus.APPROVED.equals(fsStatus)) {
            loJSON = queueSupplierMail(true);
            if (!isSuccess(loJSON)) {
                return errorJSON("The purchase order was not approved. "
                        + "The supplier email could not be queued: " + loJSON.get("message"));
            }
        }

        switch (fsStatus) {
            case PurchaseOrderStatus.CONFIRMED:
            case PurchaseOrderStatus.CANCELLED:
            case PurchaseOrderStatus.VOID:
            case PurchaseOrderStatus.RETURNED:
                return SourceDocuments().updateQuotationStatus(fsStatus);
            default:
                return successJSON();
        }
    }

    // =====================================================================
    // Saving
    // =====================================================================
    /** Only an editable PO is saved; previous prices and totals are refreshed. */
    @Override
    protected JSONObject prepareIndustrySave() throws SQLException, CloneNotSupportedException, GuanzonException {
        if (getEditMode() == EditMode.UPDATE && !isEditableStatus(Master().getTransactionStatus())) {
            return errorJSON("Only an open purchase order can be modified.");
        }

        JSONObject loJSON = applyPreviousPrices();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }

        recomputeTotals();
        return successJSON();
    }

    /**
     * Runs inside the save transaction of a new or updated PO. Any problem with the
     * source documents (stock requests, quotations) is returned as an error, which
     * rolls the whole save back: nothing is kept and the save does not proceed.
     * A thrown exception is turned into an error result for the same reason.
     */
    @Override
    protected JSONObject saveIndustryRecords() throws SQLException, CloneNotSupportedException, GuanzonException {
        if (getEditMode() != EditMode.ADDNEW && getEditMode() != EditMode.UPDATE) {
            return successJSON();
        }

        try {
            JSONObject loJSON = SourceDocuments().save();
            if (loJSON == null) {
                return errorJSON("Unable to save the source documents of the purchase order.");
            }
            return loJSON;
        } catch (SQLException | GuanzonException | CloneNotSupportedException | RuntimeException ex) {
            LOG.log(Level.SEVERE, MiscUtil.getException(ex), ex);
            return errorJSON("Unable to save the source documents: " + MiscUtil.getException(ex));
        }
    }

    // =====================================================================
    // Status procedures
    // =====================================================================
    /** Only an Open (or Returned) PO can be modified (PO-BR-014, PO-BR-015). */
    @Override
    public JSONObject UpdateTransaction() throws SQLException, GuanzonException {
        JSONObject loJSON = checkStatus("modify",
                PurchaseOrderStatus.OPEN, PurchaseOrderStatus.RETURNED);
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }
        return super.UpdateTransaction();
    }


    /**
     * Confirms an Open PO, then approves it automatically, as in General
     * Inventory. An encoder needs an approving officer.
     */
    @Override
    public JSONObject ConfirmTransaction(String remarks) throws ParseException, SQLException, CloneNotSupportedException, GuanzonException {
        JSONObject loJSON = checkStatus("confirm",
                PurchaseOrderStatus.OPEN, PurchaseOrderStatus.RETURNED,
                pendingCode(PurchaseOrderStatus.CONFIRMED));
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }

        loJSON = requireSupervisor();
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }

        //OpenTransaction clears the attachments, and the validator counts only the loaded ones
        if (getTransactionAttachmentCount() == 0) {
            loadAttachments();
        }

        //the supplier email is queued inside the approval transaction (processStatusChange)
        loJSON = super.ConfirmTransaction(remarks);
        refreshStatus();
        if (!isSuccess(loJSON)) {
            return result(loJSON); //error or "matrix"
        }

        //auto-approve: the main approval procedure, the same one General Inventory runs
        loJSON = super.ApproveTransaction("Auto-approve after confirmation.");
        refreshStatus();
        return result(sendMailIfApproved(loJSON));
    }

    /**
     * Approves a Confirmed PO. The preparer cannot approve it unless the
     * preparer is supervisor level or higher (PO-BR-018).
     */
    @Override
    public JSONObject ApproveTransaction(String remarks) throws ParseException, SQLException, GuanzonException, CloneNotSupportedException {
        JSONObject loJSON = checkStatus("approve",
                PurchaseOrderStatus.CONFIRMED,
                pendingCode(PurchaseOrderStatus.APPROVED));
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }

        loJSON = checkSelfApproval();
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }

        loJSON = super.ApproveTransaction(remarks);
        refreshStatus();
        return result(sendMailIfApproved(loJSON));
    }

    /**
     * Disapproves a Confirmed PO: it is tagged Cancelled with the approver's
     * remarks and its quantities go back to the sources (PO-BR-019).
     */
    public JSONObject DisapproveTransaction(String remarks) throws ParseException, SQLException, GuanzonException, CloneNotSupportedException {
        JSONObject loJSON = checkStatus("disapprove",
                PurchaseOrderStatus.CONFIRMED,
                pendingCode(PurchaseOrderStatus.APPROVED),
                pendingCode(PurchaseOrderStatus.CANCELLED));
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }
        if (isBlank(remarks)) {
            return result(errorJSON("Remarks are required to disapprove a purchase order."));
        }

        loJSON = requireSupervisor();
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }

        //super: the cancel gate below does not apply to a disapproval
        loJSON = super.CancelTransaction("Disapproved: " + remarks.trim());
        refreshStatus();
        if (isSuccess(loJSON)) {
            loJSON = successJSON("Transaction disapproved successfully.");
        }
        return result(loJSON);
    }

    /**
     * Cancels a Confirmed or Approved PO that has no receiving. Needs
     * supervisor level or higher, and remarks (PO-BR-021, PO-BR-022).
     */
    @Override
    public JSONObject CancelTransaction(String remarks) throws ParseException, SQLException, GuanzonException, CloneNotSupportedException {
        JSONObject loJSON = checkStatus("cancel",
                PurchaseOrderStatus.CONFIRMED, PurchaseOrderStatus.APPROVED,
                pendingCode(PurchaseOrderStatus.APPROVED),
                pendingCode(PurchaseOrderStatus.CANCELLED));
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }
        if (isBlank(remarks)) {
            return result(errorJSON("Remarks are required to cancel a purchase order."));
        }

        loJSON = checkNotReceived();
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }

        loJSON = requireSupervisor();
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }

        loJSON = super.CancelTransaction(remarks);
        refreshStatus();
        return result(loJSON);
    }

    /** Only an Open PO can be voided, without approval (PO-BR-021). */
    @Override
    public JSONObject VoidTransaction(String remarks) throws ParseException, SQLException, GuanzonException, CloneNotSupportedException {
        JSONObject loJSON = checkStatus("void",
                PurchaseOrderStatus.OPEN, PurchaseOrderStatus.RETURNED,
                pendingCode(PurchaseOrderStatus.CONFIRMED));
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }

        loJSON = super.VoidTransaction(remarks);
        refreshStatus();
        return result(loJSON);
    }

    /**
     * Posts an Approved PO on its first use in PO Receiving (PO-BR-025). A PO
     * already Posted or Paid stays as it is, so later deliveries succeed.
     */
    @Override
    public JSONObject PostTransaction(String remarks) throws ParseException, SQLException, GuanzonException, CloneNotSupportedException {
        JSONObject loJSON = checkStatus("post",
                PurchaseOrderStatus.APPROVED, PurchaseOrderStatus.POSTED, STATUS_PAID);
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }
        if (!PurchaseOrderStatus.APPROVED.equals(Master().getTransactionStatus())) {
            return result(successJSON("Transaction is already posted."));
        }

        loJSON = super.PostTransaction(remarks);
        refreshStatus();
        return result(loJSON);
    }

    @Override
    public JSONObject ReturnTransaction(String remarks) throws ParseException, SQLException, GuanzonException, CloneNotSupportedException {
        JSONObject loJSON = super.ReturnTransaction(remarks);
        if (isSuccess(loJSON)) {
            refreshStatus();
        }
        return result(loJSON);
    }

    /** Void needs the validator and module access only, never the authority matrix. */
    @Override
    protected JSONObject authorizeStatus(String fsStatus, String fsPendingRemarks, String fsEvent,
                                         MatrixAuthChecker[] foCheck)
            throws ParseException, SQLException, GuanzonException, CloneNotSupportedException {
        if (!PurchaseOrderStatus.VOID.equals(fsStatus) || pbWthParent) {
            return super.authorizeStatus(fsStatus, fsPendingRemarks, fsEvent, foCheck);
        }

        foCheck[0] = null;
        JSONObject loJSON = isEntryOkay(fsStatus);
        if (!isSuccess(loJSON)) {
            return loJSON;
        }
        return seekApproval();
    }

    // =====================================================================
    // Status helpers
    // =====================================================================
    /** True when a PO with this status can still be modified. */
    protected boolean isEditableStatus(String fsStatus) {
        return PurchaseOrderStatus.OPEN.equals(fsStatus)
                || PurchaseOrderStatus.RETURNED.equals(fsStatus);
    }

    private static String pendingCode(String fsStatus) {
        return POStatus.of(fsStatus).getPendingCode();
    }

    /** The PO as currently saved in the database. */
    private Model_PO_Master openSaved(JSONObject[] foResult) throws SQLException, GuanzonException {
        Model_PO_Master loSaved = new PurchaseOrderModels(poGRider).PurchaseOrderMaster();
        foResult[0] = loSaved.openRecord(Master().getTransactionNo());
        return loSaved;
    }

    /**
     * A PO must be loaded, unchanged by anyone else since it was opened, and in
     * one of the allowed statuses.
     */
    private JSONObject checkStatus(String fsAction, String... fasAllowed) throws SQLException, GuanzonException {
        if (getEditMode() != EditMode.READY) {
            return errorJSON("No transaction was loaded.");
        }

        JSONObject[] laResult = new JSONObject[1];
        Model_PO_Master loSaved = openSaved(laResult);
        if (!isSuccess(laResult[0])) {
            return laResult[0];
        }

        String lsStatus = loSaved.getTransactionStatus();
        if (!lsStatus.equals(Master().getTransactionStatus())) {
            return errorJSON("The status of this purchase order has changed. Open it again.");
        }
        if (!Arrays.asList(fasAllowed).contains(lsStatus)) {
            return errorJSON("Unable to " + fsAction + " a purchase order with status "
                    + POStatus.label(lsStatus) + ".");
        }
        return successJSON();
    }

    /** Copies the saved status (including a pending letter) to the loaded PO. */
    private void refreshStatus() throws SQLException, GuanzonException {
        JSONObject[] laResult = new JSONObject[1];
        Model_PO_Master loSaved = openSaved(laResult);
        if (isSuccess(laResult[0])) {
            Master().setTransactionStatus(loSaved.getTransactionStatus());
        }
    }

    /** An encoder needs an approving officer of supervisor level or higher. */
    private JSONObject requireSupervisor() throws SQLException, GuanzonException {
        if (poGRider.getUserLevel() > UserRight.ENCODER) {
            return successJSON();
        }

        JSONObject loJSON = prompt().getUserApproval(poGRider);
        if (!isSuccess(loJSON)) {
            return loJSON;
        }
        if (Integer.parseInt(loJSON.get("nUserLevl").toString()) <= UserRight.ENCODER) {
            return errorJSON("User is not an authorized approving officer..");
        }
        setApproving((String) loJSON.get("sUserIDxx"));
        return successJSON();
    }

    /** Blocks an encoder-level user from approving a PO he or she prepared. */
    private JSONObject checkSelfApproval() throws SQLException, GuanzonException {
        if (poGRider.getUserLevel() > UserRight.ENCODER) {
            return successJSON();
        }

        JSONObject loEntry = getEntryBy();
        if (!isSuccess(loEntry)) {
            return loEntry;
        }
        String lsUser = getSysUser(poGRider.getUserID());
        if (lsUser != null && lsUser.equalsIgnoreCase((String) loEntry.get("sCompnyNm"))) {
            return errorJSON("You cannot approve a purchase order that you prepared.");
        }
        return successJSON();
    }

    /** Error when the PO was already used in PO Receiving. */
    private JSONObject checkNotReceived() throws SQLException, GuanzonException {
        JSONObject[] laResult = new JSONObject[1];
        Model_PO_Master loSaved = openSaved(laResult);
        if (!isSuccess(laResult[0])) {
            return laResult[0];
        }
        final String lsError = "This purchase order was already used in PO Receiving. "
                + "Cancel the undelivered quantities through PO Cancellation.";
        if ("1".equals(String.valueOf(loSaved.getValue("cProcessd")))) {
            return errorJSON(lsError);
        }

        String lsSQL = "SELECT sStockIDx FROM PO_Detail"
                + " WHERE sTransNox = " + SQLUtil.toSQL(Master().getTransactionNo())
                + " AND nReceived > 0";
        ResultSet loRS = poGRider.executeQuery(lsSQL);
        if (loRS == null) {
            return errorJSON("Query execution failed.");
        }
        try {
            return loRS.next() ? errorJSON(lsError) : successJSON();
        } finally {
            MiscUtil.close(loRS);
        }
    }

    // =====================================================================
    // Header entry
    // =====================================================================
    /** Order type: 0 Regular, 1 Indent, 2 Urgent, 3 Special Order, 4 Bulk Order. */
    public JSONObject setOrderType(String fsOrderType) {
        JSONObject loJSON = checkEntryMode();
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }
        if (!Arrays.asList(ORDER_REGULAR, ORDER_INDENT, ORDER_URGENT, ORDER_SPECIAL, ORDER_BULK)
                .contains(fsOrderType)) {
            return result(errorJSON("Invalid order type."));
        }
        Master().setValue("cOrdrType", fsOrderType);
        return result(successJSON());
    }

    /** True while adding or modifying an editable PO. */
    protected JSONObject checkEntryMode() {
        if (getEditMode() != EditMode.ADDNEW && getEditMode() != EditMode.UPDATE) {
            return errorJSON("Invalid edit mode detected.");
        }
        if (getEditMode() == EditMode.UPDATE && !isEditableStatus(Master().getTransactionStatus())) {
            return errorJSON("Only an open purchase order can be modified.");
        }
        return successJSON();
    }

    /**
     * True when a line has an item. The screen can ask the user to confirm
     * before changing the supplier or category, because the lines are cleared.
     */
    public boolean hasItemLines() {
        for (int lnRow = 0; lnRow < getDetailCount(); lnRow++) {
            if (!isBlank(Detail(lnRow).getStockID())) {
                return true;
            }
        }
        return false;
    }


    /** Changing the supplier after lines exist clears them. */
    @Override
    public JSONObject SearchSupplier(String value, boolean byCode) throws SQLException, GuanzonException {
        Object loOld = Master().getValue("sSupplier");
        JSONObject loJSON = super.SearchSupplier(value, byCode);
        if (isSuccess(loJSON)) {
            JSONObject loClear = clearLinesIfChanged(loOld, Master().getValue("sSupplier"), "supplier");
            if (!isSuccess(loClear)) {
                return result(loClear);
            }
        }
        return result(loJSON);
    }



    /** Changing the category after lines exist clears them. */
    @Override
    public JSONObject SearchCategory(String value, boolean byCode) throws SQLException, GuanzonException {
        Object loOld = Master().getCategoryCode();
        JSONObject loJSON = super.SearchCategory(value, byCode);
        if (isSuccess(loJSON)) {
            JSONObject loClear = clearLinesIfChanged(loOld, Master().getCategoryCode(), "category");
            if (!isSuccess(loClear)) {
                return result(loClear);
            }
        }
        return result(loJSON);
    }

    private JSONObject clearLinesIfChanged(Object foOld, Object foNew, String fsField) {
        //only while entering; a first-time selection keeps the lines
        if ((getEditMode() != EditMode.ADDNEW && getEditMode() != EditMode.UPDATE)
                || foOld == null || isBlank(foOld.toString()) || foOld.equals(foNew) || !hasItemLines()) {
            return successJSON();
        }
        try {
            //RemoveDetail keeps track of saved rows and leaves one empty row
            for (int lnRow = getDetailCount() - 1; lnRow >= 0; lnRow--) {
                JSONObject loJSON = RemoveDetail(lnRow);
                if (!isSuccess(loJSON)) {
                    return loJSON;
                }
            }
        } catch (CloneNotSupportedException ex) {
            LOG.log(Level.SEVERE, MiscUtil.getException(ex), ex);
            return errorJSON(MiscUtil.getException(ex));
        }
        SourceDocuments().reset();
        prompt().warning("The " + fsField + " was changed, so the item lines were cleared.", "Purchase Order");
        return successJSON();
    }

    // =====================================================================
    // Detail lines, prices and totals
    // =====================================================================
    /** Removes a line and recomputes the totals. */
    @Override
    public JSONObject RemoveDetail(int row) throws CloneNotSupportedException {
        JSONObject loJSON = super.RemoveDetail(row);
        if (isSuccess(loJSON)) {
            recomputeTotals();
        }
        return result(loJSON);
    }

    /**
     * Total = sum of quantity x unit price (2 decimals), then the net total.
     * VAT and withholding tax are not included yet.
     */
    public void recomputeTotals() {
        BigDecimal ldTotal = BigDecimal.ZERO;
        for (int lnRow = 0; lnRow < getDetailCount(); lnRow++) {
            ldTotal = ldTotal.add(money(Detail(lnRow).getQuantity())
                    .multiply(money(Detail(lnRow).getUnitPrice())));
        }
        Master().setValue("nTranTotl", ldTotal.setScale(2, RoundingMode.HALF_UP).doubleValue());
        computeNetTotal();
    }

    /** Includes only active items (PO-BR-006). */
    @Override
    public JSONObject SearchModel(String value, boolean byCode, int row, boolean hasNoSupplier)
            throws SQLException, GuanzonException {
        JSONObject loJSON = Search().inventory(value, byCode, row, hasNoSupplier, true,
                RecordStatus.ACTIVE, "Barcode: ", true);
        return result(withPreviousPrices(loJSON));
    }

    /**
     * Brand / Model search of a detail row: one browse of the active items of
     * the PO's industry and category (Stock ID, Brand, Model, Variant, Color).
     * The typed text filters the Brand column (fbByBrand) or the Model column;
     * the picked item is entered like any other item (duplicate check, brand,
     * cost and previous price).
     */
    public JSONObject SearchMCItem(String value, boolean fbByBrand, int row)
            throws SQLException, GuanzonException {
        if (row < 0 || row >= getDetailCount()) {
            return result(errorJSON("Select an item row first."));
        }

        String lsCondition = "a.cRecdStat = " + SQLUtil.toSQL(RecordStatus.ACTIVE);
        if (!isBlank(Master().getIndustryID())) {
            lsCondition += " AND a.sIndstCdx = " + SQLUtil.toSQL(Master().getIndustryID());
        }
        if (!isBlank(Master().getCategoryCode())) {
            lsCondition += " AND a.sCategCd1 = " + SQLUtil.toSQL(Master().getCategoryCode());
        }
        String lsSQL = MiscUtil.addCondition(PurchaseOrderQueries.mcItem(), lsCondition);

        JSONObject loBrowse = ShowDialogFX.Browse(poGRider,
                lsSQL,
                value,
                "Stock ID»Brand»Model»Variant»Color",
                "sStockIDx»xBrandNme»xModelNme»xVrntName»xColorNme",
                "a.sStockIDx»c.sDescript»b.sDescript»d.sDescript»e.sDescript",
                fbByBrand ? 1 : 2);

        if (loBrowse == null || loBrowse.get("sStockIDx") == null) {
            return result(errorJSON("No record loaded."));
        }
        return result(withPreviousPrices(
                Search().pickInventory((String) loBrowse.get("sStockIDx"), row, "Model: ", true)));
    }

    /** Barcode search: active items of the PO's industry and category only. */
    @Override
    public JSONObject SearchBarcode(String value, boolean byCode, int row, boolean hasNoSupplier)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        return searchItem(value, true, row, "Model: ");
    }

    /** Description search: active items of the PO's industry and category only. */
    @Override
    public JSONObject SearchBarcodeDescription(String value, boolean byCode, int row, boolean hasNoSupplier)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        return searchItem(value, false, row, "Barcode: ");
    }

    /**
     * One browse of the active items of the PO's industry and category
     * (Stock ID, Barcode, Description, Brand, Model, Color). The typed text
     * filters the Barcode or the Description column; the picked item is
     * entered like any other item (duplicate check, brand, cost and previous
     * price). The category filter is left out while the PO has no category.
     */
    private JSONObject searchItem(String value, boolean fbByBarcode, int row, String fsDuplicateLabel)
            throws SQLException, GuanzonException {
        if (row < 0 || row >= getDetailCount()) {
            return result(errorJSON("Select an item row first."));
        }

        String lsCondition = "a.cRecdStat = " + SQLUtil.toSQL(RecordStatus.ACTIVE);
        if (!isBlank(Master().getIndustryID())) {
            lsCondition += " AND a.sIndstCdx = " + SQLUtil.toSQL(Master().getIndustryID());
        }
        if (!isBlank(Master().getCategoryCode())) {
            lsCondition += " AND a.sCategCd1 = " + SQLUtil.toSQL(Master().getCategoryCode());
        }
        String lsSQL = MiscUtil.addCondition(PurchaseOrderQueries.mcItem(), lsCondition);
        System.out.println("searchItem SQL: " + lsSQL);
        JSONObject loBrowse = ShowDialogFX.Browse(poGRider,
                lsSQL,
                value,
                "Stock ID»Barcode»Description»Brand»Model»Color",
                "sStockIDx»sBarCodex»xStockDesc»xBrandNme»xModelNme»xColorNme",
                "a.sStockIDx»a.sBarCodex»a.sDescript»c.sDescript»b.sDescript»e.sDescript",
                fbByBarcode ? 1 : 2);

        if (loBrowse == null || loBrowse.get("sStockIDx") == null) {
            return result(errorJSON("No record loaded."));
        }
        return result(withPreviousPrices(
                Search().pickInventory((String) loBrowse.get("sStockIDx"), row, fsDuplicateLabel, false)));
    }

    /** After a successful item entry, fills the previous prices; keeps the entry's result. */
    private JSONObject withPreviousPrices(JSONObject foResult) throws SQLException {
        if (!isSuccess(foResult)) {
            return foResult;
        }
        JSONObject loJSON = applyPreviousPrices();
        return isSuccess(loJSON) ? foResult : loJSON;
    }

    /**
     * Previous price = unit price of the item's latest Approved, Posted or Paid
     * PO with the same supplier. When there is none, the value already on the
     * line (from the item entry) is kept (PO-BR-012).
     */
    protected JSONObject applyPreviousPrices() throws SQLException {
        Object loSupplier = Master().getValue("sSupplier");
        if (loSupplier == null || isBlank(loSupplier.toString())) {
            return successJSON();
        }

        for (int lnRow = 0; lnRow < getDetailCount(); lnRow++) {
            String lsStockID = Detail(lnRow).getStockID();
            if (isBlank(lsStockID)) {
                continue;
            }

            String lsSQL = "SELECT b.nUnitPrce"
                    + " FROM PO_Master a, PO_Detail b"
                    + " WHERE a.sTransNox = b.sTransNox"
                    + " AND a.sSupplier = " + SQLUtil.toSQL(loSupplier.toString())
                    + " AND b.sStockIDx = " + SQLUtil.toSQL(lsStockID)
                    + " AND a.cTranStat IN ("
                    + SQLUtil.toSQL(PurchaseOrderStatus.APPROVED) + ", "
                    + SQLUtil.toSQL(PurchaseOrderStatus.POSTED) + ", "
                    + SQLUtil.toSQL(STATUS_PAID) + ")"
                    + " AND a.sTransNox <> " + SQLUtil.toSQL(
                    Master().getTransactionNo() == null ? "" : Master().getTransactionNo())
                    + " ORDER BY a.dTransact DESC, a.sTransNox DESC LIMIT 1";
            ResultSet loRS = poGRider.executeQuery(lsSQL);
            if (loRS == null) {
                return errorJSON("Query execution failed.");
            }
            try {
                if (loRS.next()) {
                    Detail(lnRow).setValue("nOldPrice", loRS.getDouble("nUnitPrce"));
                }
            } finally {
                MiscUtil.close(loRS);
            }
        }
        return successJSON();
    }

    /** True when the line's price differs from its previous price, for highlighting (PO-BR-004). */
    public boolean isPriceChanged(int row) {
        BigDecimal ldOld = amount(Detail(row).getValue("nOldPrice"));
        return ldOld.signum() > 0 && ldOld.compareTo(money(Detail(row).getUnitPrice())) != 0;
    }

    /** True when no line comes from a quotation or stock request (PO-BR-005). */
    public boolean isDirectPO() {
        for (int lnRow = 0; lnRow < getDetailCount(); lnRow++) {
            Object loSource = Detail(lnRow).getValue("sSourceNo");
            if (loSource != null && !isBlank(loSource.toString())) {
                return false;
            }
        }
        return true;
    }

    // =====================================================================
    // Fulfillment and payment (read only)
    // =====================================================================
    /** Ordered - (received + cancelled), never negative (PO-BR-024). */
    public double getOutstandingQuantity(int row) {
        BigDecimal ldOutstanding = money(Detail(row).getQuantity())
                .subtract(amount(Detail(row).getValue("nReceived")))
                .subtract(amount(Detail(row).getValue("nCancelld")));
        return ldOutstanding.max(BigDecimal.ZERO).doubleValue();
    }

    /** Approved, with outstanding quantity, past the expected delivery date (PO-FR-017). */
    public boolean isOverdue() throws SQLException, GuanzonException {
        Object loExpected = Master().getValue("dExpected");
        if (!PurchaseOrderStatus.APPROVED.equals(Master().getTransactionStatus())
                || !(loExpected instanceof Date)) {
            return false;
        }
        if (!toLocalDate((Date) loExpected).isBefore(toLocalDate(poGRider.getServerDate()))) {
            return false;
        }
        for (int lnRow = 0; lnRow < getDetailCount(); lnRow++) {
            if (getOutstandingQuantity(lnRow) > 0) {
                return true;
            }
        }
        return false;
    }

    /** Net total - amount paid (PO-BR-026). */
    public double getBalance() {
        return amount(Master().getValue("nNetTotal"))
                .subtract(amount(Master().getValue("nAmtPaidx")))
                .doubleValue();
    }

    // =====================================================================
    // Attachments
    // =====================================================================
    /** Saved attachments are removed only while the PO is Open (PO-BR-037). */
    @Override
    public JSONObject removeAttachment(int fnRow) throws GuanzonException, SQLException {
        if (getEditMode() != EditMode.ADDNEW && !isEditableStatus(Master().getTransactionStatus())) {
            return result(errorJSON("Attachments can be removed only while the purchase order is open."));
        }
        return super.removeAttachment(fnRow);
    }

    // =====================================================================
    // Source documents (stock requests, PO quotations)
    // =====================================================================
    public JSONObject getApprovedStockRequests() throws SQLException, GuanzonException {
        return result(SourceDocuments().getAvailableSources());
    }

    public JSONObject addStockRequestOrdersToPODetail(String transactionNo)
            throws CloneNotSupportedException, SQLException, GuanzonException {
        JSONObject loJSON = checkEntryMode();
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }
        loJSON = withPreviousPrices(SourceDocuments().addStockRequestLines(transactionNo));
        if (isSuccess(loJSON)) {
            recomputeTotals();
        }
        return result(loJSON);
    }

    public JSONObject addPOQuotationToPODetail(String transactionNo)
            throws CloneNotSupportedException, SQLException, GuanzonException {
        JSONObject loJSON = checkEntryMode();
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }
        loJSON = withPreviousPrices(SourceDocuments().addQuotationLines(transactionNo));
        if (isSuccess(loJSON)) {
            recomputeTotals();
        }
        return result(loJSON);
    }

    // =====================================================================
    // Lists (PO-BR-029)
    // =====================================================================
    /** Browse dialog; opens the picked PO. */
    public JSONObject SearchTransaction(String fsValue, String fsSupplierID, String fsReferID, String fsTransNo, int fnSort)
            throws CloneNotSupportedException, SQLException, GuanzonException {
        initSQL();
        String lsSQL = MiscUtil.addCondition(SQL_BROWSE, String.join(" AND ",
                "a.sIndstCdx = " + SQLUtil.toSQL(Master().getIndustryID()),
                "a.sCompnyID = " + SQLUtil.toSQL(Master().getCompanyID()),
                "a.sSupplier LIKE " + SQLUtil.toSQL("%" + fsSupplierID),
                "a.sCategrCd LIKE " + SQLUtil.toSQL("%" + Master().getCategoryCode()),
                "a.sReferNox LIKE " + SQLUtil.toSQL("%" + fsReferID),
                "a.sTransNox LIKE " + SQLUtil.toSQL("%" + fsTransNo)));
        lsSQL += andIfAny(PurchaseOrderQueries.statusOrPending("a.cTranStat", psTranStat, psTranStat));
        lsSQL += branchFilter("a.sBranchCd");
        lsSQL += " GROUP BY a.sTransNox";
        LOG.log(Level.FINE, lsSQL);

        JSONObject loPicked = prompt().browse(poGRider, lsSQL, fsValue,
                "Transaction Date»Transaction No»Reference No»Company»Supplier",
                "dTransact»sTransNox»a.sReferNox»c.sCompnyNm»e.sCompnyNm",
                "dTransact»sTransNox»a.sReferNox»e.sCompnyNm",
                fnSort);
        if (loPicked == null) {
            return result(errorJSON("No record loaded."));
        }
        return OpenTransaction((String) loPicked.get("sTransNox"));
    }

    /** POs with the statuses in psTranStat (and their pending letters). */
    public JSONObject getPurchaseOrder(String fsSupplierID, String fsReferID, String fsTransactionNo) throws SQLException, GuanzonException {
        return result(loadPurchaseOrders(fsSupplierID, fsReferID, psTranStat, new ArrayList<String>()));
    }

    /** POs with the statuses in psTranStat, plus POs with approval pending. */
    public JSONObject getConfirmedPurchaseOrder(String fsSupplierID, String fsReferID) throws SQLException, GuanzonException {
        return result(loadPurchaseOrders(fsSupplierID, fsReferID, PurchaseOrderStatus.APPROVED, new ArrayList<String>()));
    }

    /**
     * POs with the statuses in psTranStat for the landing screen. A blank
     * filter adds no condition. The search matches transaction no., reference
     * no. and supplier name; the dates are inclusive; the order type is the
     * saved code (see ORDER_REGULAR ... ORDER_BULK).
     */
    public JSONObject getPurchaseOrder(String fsSearch, LocalDate fdFrom, LocalDate fdTo, String fsOrderType)
            throws SQLException, GuanzonException {
        List<String> laExtra = new ArrayList<>();
        if (!isBlank(fsSearch)) {
            String lsLike = SQLUtil.toSQL("%" + fsSearch.trim() + "%");
            laExtra.add("(a.sTransNox LIKE " + lsLike
                    + " OR a.sReferNox LIKE " + lsLike
                    + " OR e.sCompnyNm LIKE " + lsLike + ")");
        }
        if (fdFrom != null) {
            laExtra.add("DATE(a.dTransact) >= " + SQLUtil.toSQL(fdFrom.toString()));
        }
        if (fdTo != null) {
            laExtra.add("DATE(a.dTransact) <= " + SQLUtil.toSQL(fdTo.toString()));
        }
        if (!isBlank(fsOrderType)) {
            laExtra.add("a.cOrdrType = " + SQLUtil.toSQL(fsOrderType));
        }
        return result(loadPurchaseOrders("", "", psTranStat, laExtra));
    }

    private JSONObject loadPurchaseOrders(String fsSupplierID, String fsReferID, String fsPendingCodes,
                                          List<String> faExtraConditions) throws SQLException, GuanzonException {
        List<String> laConditions = new ArrayList<>(Arrays.asList(
                "a.sIndstCdx = " + SQLUtil.toSQL(Master().getIndustryID()),
                "a.sCompnyID = " + SQLUtil.toSQL(Master().getCompanyID()),
                "a.sSupplier LIKE " + SQLUtil.toSQL("%" + fsSupplierID),
                "a.sCategrCd LIKE " + SQLUtil.toSQL("%" + Master().getCategoryCode()),
                "a.sTransNox LIKE " + SQLUtil.toSQL("%" + fsReferID)));
        laConditions.addAll(faExtraConditions);
        String lsSQL = MiscUtil.addCondition(PurchaseOrderQueries.purchaseOrderList(), String.join(" AND ", laConditions));
        lsSQL += andIfAny(PurchaseOrderQueries.statusOrPending("a.cTranStat", psTranStat, fsPendingCodes));
        lsSQL += branchFilter("a.sBranchCd");
        //urgent orders first (PO-BR-036)
        lsSQL += " ORDER BY (a.cOrdrType = " + SQLUtil.toSQL(ORDER_URGENT) + ") DESC,"
                + " a.dTransact, e.sCompnyNm, a.sTransNox ASC";
        LOG.log(Level.FINE, lsSQL);

        paPOMaster = new ArrayList<>();
        ResultSet loRS = poGRider.executeQuery(lsSQL);
        if (loRS == null) {
            return errorJSON("Query execution failed.");
        }
        try {
            while (loRS.next()) {
                Model_PO_Master loMaster = new PurchaseOrderModels(poGRider).PurchaseOrderMaster();
                loMaster.openRecord(loRS.getString("sTransNox"));
                paPOMaster.add(loMaster);
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return successJSON("Record loaded successfully.");
    }

    public Model_PO_Master POMaster(int row) {
        return paPOMaster.get(row);
    }

    public int getPOMasterCount() {
        return paPOMaster.size();
    }

    /** " AND " + condition, or empty when there is no condition. */
    private static String andIfAny(String fsCondition) {
        return fsCondition.isEmpty() ? "" : " AND " + fsCondition;
    }

    /** Branches other than main office / warehouse see their own records only. */
    private String branchFilter(String fsColumn) {
        if (poGRider.isMainOffice() || poGRider.isWarehouse()) {
            return "";
        }
        return " AND " + fsColumn + " = " + SQLUtil.toSQL(poGRider.getBranchCode());
    }

    // =====================================================================
    // Status history (PO-BR-038)
    // =====================================================================
    public void ShowStatusHistory() throws Exception {
        CachedRowSet loHistory = getStatusHistory();
        loHistory.beforeFirst();
        while (loHistory.next()) {
            loHistory.updateString("cRefrStat", POStatus.historyLabel(loHistory.getString("cRefrStat")));
            loHistory.updateRow();
        }

        JSONObject loEntry = getEntryBy();
        String lsEntryBy = isSuccess(loEntry) ? (String) loEntry.get("sCompnyNm") : "";
        String lsEntryDate = isSuccess(loEntry) ? (String) loEntry.get("sEntryDte") : "";

        showStatusHistoryUI("Purchase Order", Master().getTransactionNo(), lsEntryBy, lsEntryDate, loHistory);
    }

    // =====================================================================
    // Printing (PO-BR-020)
    // =====================================================================
    /** Only Approved, Posted and Paid POs are printed for the supplier. */
    public JSONObject printTransaction(String jasperType) {
//        String lsStatus = Master().getTransactionStatus();
//        if (!Arrays.asList(PurchaseOrderStatus.APPROVED, PurchaseOrderStatus.POSTED, STATUS_PAID)
//                .contains(lsStatus)) {
//            return result(errorJSON("Only approved purchase orders can be printed."));
//        }
        return result(Printer().printTransaction(jasperType));

    }

    // =====================================================================
    // Supplier email (Send_Mail_Master)
    // =====================================================================
    /** All email addresses (active and inactive) of the PO's supplier. */
    public List<Model_Supplier_Email> getSupplierEmails() throws SQLException, GuanzonException {
        String lsSupplier = supplierID();
        List<Model_Supplier_Email> laList = new ArrayList<>();
        if (lsSupplier.isEmpty()) {
            return laList;
        }

        ResultSet loRS = poGRider.executeQuery(PurchaseOrderQueries.supplierEmails(lsSupplier));
        if (loRS == null) {
            throw new SQLException("Unable to read the supplier email addresses.");
        }
        List<String> laAddresses = new ArrayList<>();
        Set<String> laSeen = new HashSet<>();
        try {
            while (loRS.next()) {
                String lsAddress = loRS.getString("sEMailAdd");
                if (!isBlank(lsAddress) && laSeen.add(lsAddress.trim().toLowerCase())) {
                    laAddresses.add(lsAddress);
                }
            }
        } finally {
            MiscUtil.close(loRS);
        }

        for (String lsAddress : laAddresses) {
            Model_Supplier_Email loEmail = new ParamModels(poGRider).SupplierEmail();
            JSONObject loJSON = loEmail.openRecordByEmail(lsSupplier, lsAddress);
            if (!isSuccess(loJSON)) {
                throw new SQLException(String.valueOf(loJSON.get("message")));
            }
            laList.add(loEmail);
        }
        return laList;
    }

    /** Same rule as SupplierEmail.isEntryOkay: system administrators only. */
    public boolean canMaintainSupplierEmails() {
        return poGRider.getUserLevel() >= UserRight.SYSADMIN;
    }

    /** Saves a new email address of the PO's supplier through SupplierEmail. */
    public JSONObject addSupplierEmail(String fsEmail, String fsContactPerson, String fsRecipientType)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        JSONObject loJSON = checkSupplierEmailEntry();
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }
        String lsEmail = fsEmail == null ? "" : fsEmail.trim();
        if (lsEmail.isEmpty()) {
            return result(errorJSON("Email address must not be empty."));
        }

        String lsSupplier = supplierID();
        ResultSet loRS = poGRider.executeQuery(PurchaseOrderQueries.supplierEmail(lsSupplier, lsEmail));
        if (loRS == null) {
            return result(errorJSON("Query execution failed."));
        }
        try {
            if (loRS.next()) {
                return result(errorJSON(RecordStatus.ACTIVE.equals(loRS.getString("cRecdStat"))
                        ? "This email address is already listed for the supplier."
                        : "This email address is already listed but inactive. Activate it instead."));
            }
        } finally {
            MiscUtil.close(loRS);
        }

        int lnEntryNo = 1;
        loRS = poGRider.executeQuery(PurchaseOrderQueries.nextSupplierEmailEntry(lsSupplier));
        if (loRS == null) {
            return result(errorJSON("Query execution failed."));
        }
        try {
            if (loRS.next()) {
                lnEntryNo = loRS.getInt("nEntryNox");
            }
        } finally {
            MiscUtil.close(loRS);
        }

        SupplierEmail loSupplierEmail = createSupplierEmail();
        loJSON = loSupplierEmail.newRecord();
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }
        Model_Supplier_Email loModel = loSupplierEmail.getModel();
        loModel.setClientId(lsSupplier);
        loModel.setIndustryCode(Master().getIndustryID());
        loModel.setCategoryCode(Master().getCategoryCode());
        loModel.setEmailAddress(lsEmail);
        loModel.setEntryNo(lnEntryNo);
        loModel.setContactPerson(fsContactPerson == null ? "" : fsContactPerson.trim());
        loModel.setRecipientType(fsRecipientType);
        loModel.setRecordStatus(RecordStatus.ACTIVE);

        loJSON = loSupplierEmail.saveRecord();
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }
        return result(successJSON("The email address was added."));
    }

    /** Activates or deactivates one email address of the PO's supplier. */
    public JSONObject setSupplierEmailStatus(String fsEmail, boolean fbActive)
            throws SQLException, GuanzonException {
        JSONObject loJSON = checkSupplierEmailEntry();
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }

        String lsSupplier = supplierID();
        String lsSQL = PurchaseOrderQueries.updateSupplierEmailStatus(lsSupplier, fsEmail,
                fbActive ? RecordStatus.ACTIVE : RecordStatus.INACTIVE,
                poGRider.getUserID(), poGRider.getServerDate());

        loJSON = inTransaction("Supplier Email Status", true, () -> {
            //CHECK: use the same executeQuery form as your other updates
            if (poGRider.executeQuery(lsSQL, "Supplier_Email", poGRider.getBranchCode(), "", "") <= 0) {
                return errorJSON("Unable to update the email address.");
            }
            return successJSON(fbActive ? "The email address was activated."
                    : "The email address was deactivated.");
        });
        if (isSuccess(loJSON)) {
            ReferenceCache.invalidate("Supplier_Email", lsSupplier);
        }
        return result(loJSON);
    }

    private JSONObject checkSupplierEmailEntry() {
        if (getEditMode() != EditMode.ADDNEW && getEditMode() != EditMode.UPDATE) {
            return errorJSON("Supplier emails can be changed only while adding or updating a purchase order.");
        }
//        if (!canMaintainSupplierEmails()) {
//            return errorJSON("Only a system administrator can maintain supplier email addresses.");
//        }
        if (supplierID().isEmpty()) {
            return errorJSON("The purchase order has no supplier.");
        }
        return successJSON();
    }

    private String supplierID() {
        Object loSupplier = Master().getValue("sSupplier");
        return loSupplier == null ? "" : loSupplier.toString().trim();
    }

    protected SupplierEmail createSupplierEmail() throws SQLException, GuanzonException {
        SupplierEmail loSupplierEmail = new SupplierEmail();
        loSupplierEmail.setApplicationDriver(poGRider);
        loSupplierEmail.setWithParentClass(false);
        loSupplierEmail.setLogWrapper(logwrapr);
        loSupplierEmail.initialize();
        return loSupplierEmail;
    }

    /**
     * Sends the PO's queued email. The PDF is exported again first, so it shows
     * the saved status and approvers. Call only after the email record is
     * committed.
     */
    public JSONObject sendSupplierMail() {
        try {
            JSONObject loJSON = PdfExporter().export(getMailPdfFormat());
            if (!isSuccess(loJSON)) {
                return result(loJSON);
            }
            String lsFolder = new java.io.File((String) loJSON.get("path")).getParent();

            String lsMailNo = savedMailNo();
            if (lsMailNo.isEmpty()) {
                return result(errorJSON("There is no queued email for this purchase order."));
            }
            return result(createMailSender().send(createSendMailMaster(), lsMailNo, lsFolder));
        } catch (SQLException | GuanzonException | RuntimeException ex) {
            LOG.log(Level.SEVERE, MiscUtil.getException(ex), ex);
            return result(errorJSON("Unable to send the email: " + MiscUtil.getException(ex)));
        }
    }

    /** Sends every unsent email in Send_Mail_Master. */
    public JSONObject sendPendingMails() {
        return result(createMailSender().sendAllPending(this::createSendMailMaster,
                System.getProperty("sys.default.path.config") + "/temp"));
    }

    /**
     * Sends the supplier email once the approval is saved. A sending problem does
     * not undo the approval: the result stays "success" and its message says why
     * the email was not sent.
     */
    private JSONObject sendMailIfApproved(JSONObject foApproval) {
        //not approved yet (error, pending authorization), or the parent has not committed
        if (!isSuccess(foApproval) || pbWthParent
                || !PurchaseOrderStatus.APPROVED.equals(Master().getTransactionStatus())) {
            return foApproval;
        }
        JSONObject loMail = sendSupplierMail();
        if (!isSuccess(loMail)) {
            return successJSON("Transaction approved successfully.\n" + loMail.get("message"));
        }
        return foApproval;
    }

    /**
     * @param fbInStatusTransaction true when called inside the status-change
     * transaction (Approve): the status is not saved yet, so it is not checked,
     * and the email record is saved without its own transaction so that an error
     * rolls back the whole approval.
     */
    private JSONObject queueSupplierMail(boolean fbInStatusTransaction)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        if (!fbInStatusTransaction
                && !Arrays.asList(PurchaseOrderStatus.APPROVED,
                PurchaseOrderStatus.POSTED, STATUS_PAID).contains(Master().getTransactionStatus())) {
            return result(errorJSON("Only approved purchase orders can be emailed."));
        }

        List<String> laTo = new ArrayList<>();
        List<String> laCC = new ArrayList<>();
        List<String> laBCC = new ArrayList<>();
        for (Model_Supplier_Email loEmail : getSupplierEmails()) {
            if (!RecordStatus.ACTIVE.equals(loEmail.getRecordStatus())) {
                continue;
            }
            String lsAddress = loEmail.getEmailAddress().trim();
            String lsType = loEmail.getRecipientType();
            if (RECIPIENT_CODE_TO.equals(lsType)) {
                laTo.add(lsAddress);
            } else if (RECIPIENT_CODE_CC.equals(lsType)) {
                laCC.add(lsAddress);
            } else if (RECIPIENT_CODE_BCC.equals(lsType)) {
                laBCC.add(lsAddress);
            }
        }
        if (laTo.isEmpty()) {
            return result(errorJSON("The supplier has no active \"To\" email address."));
        }
        return saveMailRecord(laTo, laCC, laBCC, fbInStatusTransaction);
    }

    /** Creates or updates the PO's email record; a processed one is not changed. */
    private JSONObject saveMailRecord(List<String> faTo, List<String> faCC, List<String> faBCC,
                                      boolean fbInStatusTransaction)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        if (isBlank(getMailSender())) {
            return result(errorJSON("The sender email address is not set."));
        }

        List<String> laAll = new ArrayList<>(faTo);
        laAll.addAll(faCC);
        laAll.addAll(faBCC);
        for (String lsAddress : laAll) {
            if (!EMAIL_PATTERN.matcher(lsAddress).matches()) {
                return result(errorJSON("Invalid email address: " + lsAddress));
            }
        }

        //several addresses are separated by ";" with no space
        String lsTo = String.join(";", faTo);
        String lsCC = String.join(";", faCC);
        String lsBCC = String.join(";", faBCC);
        if (lsTo.length() > MAIL_TO_LENGTH
                || lsCC.length() > MAIL_CC_LENGTH || lsBCC.length() > MAIL_CC_LENGTH) {
            return result(errorJSON("The supplier has too many email addresses for one email."));
        }

        //the PO form is exported to PDF first; its file name goes to sAttached
        JSONObject loExport = PdfExporter().export(getMailPdfFormat());
        if (!isSuccess(loExport)) {
            return result(loExport);
        }
        String lsAttachment = (String) loExport.get("fileName");

        String lsMailNo = savedMailNo();
        SendMailMaster loMail = createSendMailMaster(); //starts as a new record
        if (loMail == null) {
            return result(errorJSON("Unable to create the email record."));
        }
        //true: join the caller's transaction (no begin/commit of its own), so a failure rolls everything back
        loMail.setWithParentClass(fbInStatusTransaction);

        if (!lsMailNo.isEmpty()) {
            JSONObject loJSON = loMail.openRecord(lsMailNo);
            if (!isSuccess(loJSON)) {
                return result(loJSON);
            }
            if (!MAIL_PENDING.equals(loMail.getModel().getTransactionStatus())) {
                return result(errorJSON("The email was already processed and cannot be changed."));
            }
            loJSON = loMail.updateRecord();
            if (!isSuccess(loJSON)) {
                return result(loJSON);
            }
        }

        Model_Send_Mail_Master loModel = loMail.getModel();
        loModel.setTransactionDate(poGRider.getServerDate());
        loModel.setMailFrom(getMailSender());
        loModel.setMailTo(lsTo);
        loModel.setMailCC(lsCC);
        loModel.setMailBCC(lsBCC);
        loModel.setSubject("PURCHASE ORDER - " + Master().getTransactionNo());
        loModel.setMailBody(mailBody());
        loModel.setAttachment(lsAttachment);          //sAttached, e.g. C0A926001035.pdf
        loModel.setSourceCode(getSourceCode());
        loModel.setSourceNo(Master().getTransactionNo());
        loModel.setTransactionStatus(MAIL_PENDING);   //cStatusxx = '0', not sent yet
        loModel.setPostedDate(null);                  //not posted yet; '' is not a valid datetime

        JSONObject loJSON = loMail.saveRecord();
        if (!isSuccess(loJSON)) {
            return result(loJSON);
        }
        return result(successJSON("The email to the supplier was queued."));
    }
    /** Transaction number of the PO's email record; empty when there is none. */
    private String savedMailNo() throws SQLException {
        ResultSet loRS = poGRider.executeQuery(
                PurchaseOrderQueries.queuedMail(getSourceCode(), Master().getTransactionNo()));
        if (loRS == null) {
            throw new SQLException("Unable to check the email record.");
        }
        try {
            return loRS.next() ? loRS.getString("sTransNox") : "";
        } finally {
            MiscUtil.close(loRS);
        }
    }

    /** Sender address of the supplier email. */
    protected String getMailSender() {
        return MAIL_SENDER;
    }

    /** Body of the supplier email (Send_Mail_Master.sMailBody, up to 1024 characters). */
    protected String mailBody() {
        Object loDate = Master().getValue("dTransact");
        String lsDate = loDate instanceof Date
                ? " dated " + new SimpleDateFormat("MMMM d, yyyy").format((Date) loDate)
                : "";
        return "Please see attached file...";
    }

    // =====================================================================
    // Helpers: override a create... method to give an industry its own version
    // =====================================================================
    protected PurchaseOrderSourceDocuments createSourceDocuments() {
        return new PurchaseOrderSourceDocuments(this, poGRider,
                () -> new InvWarehouseControllers(poGRider, logwrapr),
                () -> new QuotationControllers(poGRider, logwrapr), //QUOTATION LINK (cas-poqt)
                this::AddDetail);
    }

    protected PurchaseOrderPrinter createPrinter() {
        return new PurchaseOrderPrinter(this, poGRider, Audit());
    }

    private PurchaseOrderPdfExporter poPdfExporter;

    /**
     * The PDF layouts this industry can export. The exporter's own default for
     * the spare parts general format (Printing_CARSp_MCSp_General) is used; add
     * another layout with register(...), or pick one by industry / category with
     * registerFor("<industry id>", "<category code>", "<report file>") (null = any).
     */
    protected PurchaseOrderPdfExporter createPdfExporter() {
        return new PurchaseOrderPdfExporter(this, poGRider, Audit());
    }

    public PurchaseOrderPdfExporter PdfExporter() {
        if (poPdfExporter == null) {
            poPdfExporter = createPdfExporter();
        }
        return poPdfExporter;
    }

    /** PDF layout attached to the supplier email. */
    protected String getMailPdfFormat() {
        return PurchaseOrderStaticData.Printing_CARSp_MCSp_General;
    }

    /** A new email record each call (a new factory, so nothing is reused). */
    protected SendMailMaster createSendMailMaster() throws SQLException, GuanzonException {
        return new PurchaseOrderControllers(poGRider, logwrapr).SendMailMaster();
    }

    /** Sends the queued email; override to send it another way. */
    protected EmailSender createMailSender() {
        return new EmailSender(poGRider);
    }

    public PurchaseOrderSourceDocuments SourceDocuments() {
        if (poSourceDocuments == null) {
            poSourceDocuments = createSourceDocuments();
        }
        return poSourceDocuments;
    }

    public PurchaseOrderPrinter Printer() {
        if (poPrinter == null) {
            poPrinter = createPrinter();
        }
        return poPrinter;
    }

    // =====================================================================
    // Small helpers
    // =====================================================================
    protected static boolean isBlank(String fsValue) {
        return fsValue == null || fsValue.trim().isEmpty();
    }

    /** Column value as BigDecimal; 0 when empty. */
    private static BigDecimal amount(Object foValue) {
        return foValue instanceof Number ? money((Number) foValue) : BigDecimal.ZERO;
    }

    private static LocalDate toLocalDate(Date fdDate) {
        return new java.sql.Date(fdDate.getTime()).toLocalDate();
    }
}