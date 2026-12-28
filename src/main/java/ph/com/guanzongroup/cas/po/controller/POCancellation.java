package ph.com.guanzongroup.cas.po.controller;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.rowset.CachedRowSet;
import ph.com.guanzongroup.appdriver.agent.ActionAuthManager;
import ph.com.guanzongroup.appdriver.agent.MatrixAuthChecker;
import ph.com.guanzongroup.appdriver.agent.ShowDialogFX;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.agent.services.Model;
import ph.com.guanzongroup.appdriver.agent.systables.TransactionAttachment;
import ph.com.guanzongroup.appdriver.agent.services.Transaction;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.appdriver.constant.EditMode;
import ph.com.guanzongroup.appdriver.constant.UserRight;
import ph.com.guanzongroup.appdriver.iface.GValidator;
import ph.com.guanzongroup.cas.invx.InvTransCons;
import ph.com.guanzongroup.cas.invx.InventoryTransaction;
import ph.com.guanzongroup.cas.po.controller.PurchaseOrder;
import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;
import ph.com.guanzongroup.cas.po.model.Model_PO_Master;
import ph.com.guanzongroup.cas.po.services.PurchaseOrderControllers;
import ph.com.guanzongroup.cas.po.services.PurchaseOrderModels;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.cas.po.status.POCancellationRecords;
import ph.com.guanzongroup.cas.po.status.POCancellationStatus;
import ph.com.guanzongroup.cas.po.utility.Results;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Detail;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Master;
import ph.com.guanzongroup.cas.po.services.POModels;
import ph.com.guanzongroup.cas.po.validator.POCancellationValidatorFactory;
import org.json.simple.JSONArray;
import org.json.simple.parser.ParseException;

public class POCancellation extends Transaction {

    private String psIndustryCode = "";
    private String psCompanyID = "";
    private String psCategorCD = "";
    private String psApprovalUser = "";
    private List<Model> paMaster;
    private List<Model> paPurchaseOrder;

    public void setIndustryID(String industryId) {
        psIndustryCode = industryId;
    }

    public void setCompanyID(String companyId) {
        psCompanyID = companyId;
    }

    public void setCategoryID(String categoryId) {
        psCategorCD = categoryId;
    }

    public Model_PO_Cancellation_Master getMaster() {
        return (Model_PO_Cancellation_Master) poMaster;
    }

    @SuppressWarnings("unchecked")
    public List<Model_PO_Cancellation_Master> getMasterList() {
        return (List<Model_PO_Cancellation_Master>) (List<?>) paMaster;
    }

    public Model_PO_Cancellation_Master getMaster(int masterRow) {
        return (Model_PO_Cancellation_Master) paMaster.get(masterRow);

    }

    @SuppressWarnings("unchecked")
    public List<Model_PO_Cancellation_Detail> getDetailList() {
        return (List<Model_PO_Cancellation_Detail>) (List<?>) paDetail;
    }

    public Model_PO_Cancellation_Detail getDetail(int entryNo) {
        if (getMaster().getTransactionNo().isEmpty() || entryNo <= 0) {
            return null;
        }

//        //autoadd detail if empty
//        Model_PO_Cancellation_Detail lastDetail = (Model_PO_Cancellation_Detail) paDetail.get(paDetail.size() - 1);
//        String stockID = lastDetail.getStockId();
//        if (stockID != null && !stockID.trim().isEmpty()) {
//            Model_PO_Cancellation_Detail newDetail = new POModels(poGRider).POCancellationDetail();
//            newDetail.newRecord();
//            newDetail.setTransactionNo(getMaster().getTransactionNo());
//            newDetail.setEntryNo(paDetail.size() + 1);
//            paDetail.add(newDetail);
//        }
        Model_PO_Cancellation_Detail loDetail;

        //find the detail record
        for (int lnCtr = 0; lnCtr <= paDetail.size() - 1; lnCtr++) {
            loDetail = (Model_PO_Cancellation_Detail) paDetail.get(lnCtr);

            if (loDetail.getEntryNo() == entryNo) {
                return loDetail;
            }
        }

        loDetail = new POModels(poGRider).POCancellationDetail();
        loDetail.newRecord();
        loDetail.setTransactionNo(getMaster().getTransactionNo());
        loDetail.setEntryNo(entryNo);
        paDetail.add(loDetail);

        return loDetail;
    }

    @SuppressWarnings("unchecked")
    public List<Model_PO_Master> getPurchaseOrderList() {
        return (List<Model_PO_Master>) (List<?>) paPurchaseOrder;
    }

    /**
     * Seek Approval method
     *
     * @return JSON
     * @throws SQLException
     * @throws GuanzonException
     */
    public JSONObject seekApproval()
            throws SQLException, SQLException, GuanzonException {
        poJSON = new JSONObject();
        //Moved only the script for seeking of approval - Arsiela 10-15-2025 - 14:11:01

        //load authorization manager that evaluates current users authority for this process
        ActionAuthManager loAuth = new ActionAuthManager(poGRider, "cas-purchasing");
        poJSON = loAuth.isAuthorized();

        //check if currenty user is authorized
        if (!((String) poJSON.get("result")).equalsIgnoreCase("true")) {
            //show process needs authorization
            ShowMessageFX.Warning((String) poJSON.get("warning"), "Authorization Required", null);
            //get authorization from authoried personnel
            poJSON = ShowDialogFX.getUserApproval(poGRider);
            if ("error".equals((String) poJSON.get("result"))) {
                return poJSON;
            }

            //check if approving officer is authorized
            String lsUserIDxx = poJSON.get("sUserIDxx").toString();
            int lnUserLevl = Integer.parseInt(poJSON.get("nUserLevl").toString());
            poJSON = loAuth.isAuthorized(lsUserIDxx, lnUserLevl);

            //if approving is not authorized then do not continue process
            if (!((String) poJSON.get("result")).equalsIgnoreCase("true")) {
                ShowMessageFX.Warning((String) poJSON.get("warning"), "Authorization Required", null);
                poJSON.put("result", "error");
                poJSON.put("message", "User is not an authorized approving officer..");
                return poJSON;
            }
        }
        poJSON = new JSONObject();
        poJSON.put("result", "success");
        return poJSON;
    }

    public JSONObject initTransaction() throws GuanzonException, SQLException {
        SOURCE_CODE = InvTransCons.PURCHASE_ORDER_CANCELLATION;

        poMaster = new POModels(poGRider).POCancellationMaster();
        poDetail = new POModels(poGRider).POCancellationDetail();
        paMaster = new ArrayList<Model>();
        paDetail = new ArrayList<Model>();
        paPurchaseOrder = new ArrayList<Model>();
        initSQL();

        return super.initialize();
    }

    @Override
    public void initSQL() {
        SQL_BROWSE = "SELECT"
                + " a.sTransNox"
                + ", a.dTransact"
                + ", a.dTransact"
                + ", b.sCompnyNm"
                + ", c.sReferNox"
                + " FROM PO_Cancellation_Master a "
                + "     LEFT JOIN Client_Master b ON a.sSupplier = b.sClientID"
                + "     LEFT JOIN PO_Master c ON a.sSourceNo = c.sTransNox";
    }

    public JSONObject OpenTransaction(String transactionNo) throws CloneNotSupportedException, SQLException, GuanzonException {
        if (!pbWthParent) {
            //Replaced script above by calling of method Arsiela 10-15-2025 09:25:01
            poJSON = seekApproval();
            if ("error".equalsIgnoreCase((String) poJSON.get("result"))) {
                return poJSON;
            }
        }

        return openTransaction(transactionNo);
    }

    public JSONObject NewTransaction() throws SQLException, GuanzonException, CloneNotSupportedException {
        if (!pbWthParent) {
            //Replaced script above by calling of method Arsiela 10-15-2025 09:25:01
            poJSON = seekApproval();
            if ("error".equalsIgnoreCase((String) poJSON.get("result"))) {
                return poJSON;
            }
        }

        poJSON = new JSONObject();
        poJSON = newTransaction();
        if ("error".equals((String) poJSON.get("result"))) {
            return poJSON;
        }

        getMaster().setIndustryId(psIndustryCode);
        getMaster().setCompanyID(psCompanyID);
        getMaster().setCategory(psCategorCD);
        getMaster().setBranchCd(poGRider.getBranchCode());
        return poJSON;
    }

    public JSONObject SaveTransaction() throws SQLException, GuanzonException, CloneNotSupportedException {

        poJSON = super.saveTransaction();

        if ("error".equals((String) poJSON.get("result"))) {
            return poJSON;
        }
        openTransaction(getMaster().getTransactionNo());
        poJSON.put("result", "success");
        poJSON.put("message", "Transaction saved Successfully.");
        return poJSON;
    }

    public JSONObject UpdateTransaction() throws SQLException, GuanzonException {
        poJSON = new JSONObject();
        if (POCancellationStatus.CONFIRMED.equals((String) poMaster.getValue("cTranStat"))) {
            poJSON.put("result", "error");
            poJSON.put("message", "Transaction was already confirmed.");
            return poJSON;
        }

        if (POCancellationStatus.CANCELLED.equals((String) poMaster.getValue("cTranStat"))) {
            poJSON.put("result", "error");
            poJSON.put("message", "Transaction was already cancelled.");
            return poJSON;
        }

        //WI-0024 (F6, PC-BR-026): a voided cancellation is final
        if (POCancellationStatus.VOID.equals((String) poMaster.getValue("cTranStat"))) {
            return Results.error("Transaction was already voided.");
        }

        if (!pbWthParent) {
            //Replaced script above by calling of method Arsiela 10-15-2025 09:25:01
            poJSON = seekApproval();
            if ("error".equalsIgnoreCase((String) poJSON.get("result"))) {
                return poJSON;
            }
        }

        return updateTransaction();
    }

    @Override
    protected JSONObject willSave() throws SQLException, GuanzonException {
        poJSON = new JSONObject();

        poJSON = isEntryOkay(POCancellationStatus.OPEN);
        if ("error".equals((String) poJSON.get("result"))) {
            return poJSON;
        }
        int lnDetailCount = 0;
        double lnTotalAmount = 0;

        // Loop backward to safely remove
        for (int lnCtr = paDetail.size() - 1; lnCtr >= 0; lnCtr--) {
            Model_PO_Cancellation_Detail loDetail = (Model_PO_Cancellation_Detail) paDetail.get(lnCtr);

            if (loDetail == null
                    || loDetail.getStockId() == null || loDetail.getStockId().isEmpty()
                    || loDetail.getQuantity() <= 0) {
                paDetail.remove(lnCtr);
                continue;
            }

        }

        // Assign values after cleaning
        for (int lnCtr = 0; lnCtr < paDetail.size(); lnCtr++) {
            Model_PO_Cancellation_Detail loDetail = (Model_PO_Cancellation_Detail) paDetail.get(lnCtr);
            loDetail.setTransactionNo(getMaster().getTransactionNo());
            loDetail.setEntryNo(lnCtr + 1);
            lnTotalAmount += loDetail.getUnitPrice() * loDetail.getQuantity();
        }

        //WI-0024 (F6): the number of lines (it used to be saved as 0)
        lnDetailCount = paDetail.size();
        getMaster().setEntryNo(lnDetailCount);
        getMaster().setTransactionTotal(lnTotalAmount);
        if (getEditMode() == EditMode.ADDNEW) {
            getMaster().setEntryId(poGRider.Encrypt(poGRider.getUserID()));
            getMaster().setEntryDate(poGRider.getServerDate());
        }

        //WI-0024 (PC-BR-032): link the attachments to this cancellation, rename duplicates, upload unsent files
        if (poAttachments != null && poAttachments.getCount() > 0) {
            poJSON = poAttachments.prepareForSave(getMaster().getTransactionNo(), getMaster().getBranchCd());
            if (!"success".equals((String) poJSON.get("result"))) {
                return poJSON;
            }
        }

        pdModified = poGRider.getServerDate();

        poJSON = new JSONObject();
        poJSON.put("result", "success");
        return poJSON;

    }

    @Override
    protected JSONObject isEntryOkay(String status) {
        psApprovalUser = "";

        poJSON = new JSONObject();
        GValidator loValidator = POCancellationValidatorFactory.make(getMaster().getIndustryId());

        loValidator.setApplicationDriver(poGRider);
        loValidator.setTransactionStatus(status);
        loValidator.setMaster(poMaster);
        ArrayList laDetailList = new ArrayList<>(getDetailList());
        loValidator.setDetail(laDetailList);

        poJSON = loValidator.validate();
        if (poJSON.containsKey("isRequiredApproval") && Boolean.TRUE.equals(poJSON.get("isRequiredApproval"))) {
            if (poGRider.getUserLevel() <= UserRight.ENCODER) {
                poJSON = ShowDialogFX.getUserApproval(poGRider);
                if ("error".equals((String) poJSON.get("result"))) {
                    return poJSON;
                } else {
                    if (Integer.parseInt(poJSON.get("nUserLevl").toString()) <= UserRight.ENCODER) {
                        poJSON.put("result", "error");
                        poJSON.put("message", "User is not an authorized approving officer.");
                        return poJSON;
                    }
                    psApprovalUser = poJSON.get("sUserIDxx") != null
                            ? poJSON.get("sUserIDxx").toString()
                            : poGRider.getUserID();
                }
            } else {
                psApprovalUser = poGRider.getUserID();
            }
        }
        return poJSON;
    }

    public JSONObject CloseTransaction() throws SQLException, GuanzonException, CloneNotSupportedException {
        poJSON = new JSONObject();
        String lsStatus = POCancellationStatus.CONFIRMED;

        if (getEditMode() != EditMode.READY) {
            poJSON.put("result", "error");
            poJSON.put("message", "No transacton was loaded.");
            return poJSON;
        }

        //WI-0024 (rules sections 4 and 5): reason, one PO, PO still eligible; before any approval prompt
        poJSON = checkConfirm();
        if (!"success".equals((String) poJSON.get("result"))) {
            return poJSON;
        }

        MatrixAuthChecker check = null;

        if (!pbWthParent) {
            //validator
            poJSON = isEntryOkay(lsStatus);
            if (!"success".equals((String) poJSON.get("result"))) {
                return poJSON;
            }

            //get the matrix return from isEntryOkey
            JSONArray loMatrix = (JSONArray) poJSON.get("matrix");

            //Check if there is a authorization request
            if (loMatrix != null) {
                //initialized MatrixAuthChecker object
                check = new MatrixAuthChecker(poGRider, SOURCE_CODE, getMaster().getTransactionNo());
                //load the current autorization matrix request
                poJSON = check.loadAuth();

                //check if loading is okey
                if (!"success".equals((String) poJSON.get("result"))) {
                    return poJSON;
                }

                //check if authorization request is already approved by all authorizing personnel
                if (!check.isAuthOkay()) {
                    //check if authorization request allows system approval
                    if (!check.isAllowSys()) {
                        //extract the JSONObject from JSONArray
                        JSONObject loJson = (JSONObject) loMatrix.get(0);

                        //check if current user is authorized to approved this transaction
                        poJSON = MatrixAuth.authorize(poGRider, check, (String) loJson.get("sAuthType"), poGRider.getUserID());

                        //If not authorized/request system approval
                        if (!"success".equalsIgnoreCase((String) poJSON.get("result"))) {
                            poJSON = ShowDialogFX.getUserApproval(poGRider);
                            if ("error".equals((String) poJSON.get("result"))) {
                                return poJSON;
                            }

                            //check if approving officer is authorized
                            String lsUserIDxx = poJSON.get("sUserIDxx").toString();
                            //check if current user is authorized to approved this transaction
                            poJSON = MatrixAuth.authorize(poGRider, check, (String) loJson.get("sAuthType"), lsUserIDxx);
                            //user is not authorized
                            if (!"success".equalsIgnoreCase((String) poJSON.get("result"))) {
                                return poJSON;
                            }
                        }
                    }

                    //check if authorization request is already approved by all authorizing personnel
                    if (!check.isAuthOkay()) {
                        //check  the user level again then if he/she allow to approve
                        poGRider.beginTrans("UPDATE STATUS", "Close Transaction", SOURCE_CODE, getMaster().getTransactionNo());

                        lsStatus = Character.toString((char) (64 + Integer.parseInt(lsStatus)));
                        poJSON = statusChange(poMaster.getTable(), (String) poMaster.getValue("sTransNox"), "Close Transaction", lsStatus, false, true);
                        if (!"success".equals((String) poJSON.get("result"))) {
                            poGRider.rollbackTrans();
                            return poJSON;
                        }

                        poGRider.commitTrans();

                        poJSON.put("result", "matrix");
                        return poJSON;
                    }
                }
            } //there are no authorization event request
            else {
                //Replaced script above by calling of method Arsiela 10-15-2025 09:25:01
                poJSON = seekApproval();
                if ("error".equalsIgnoreCase((String) poJSON.get("result"))) {
                    return poJSON;
                }
            }
        }

        poGRider.beginTrans("UPDATE STATUS", "ConfirmTransaction", SOURCE_CODE, getMaster().getTransactionNo());
        try {
            //WI-0024 (F1, F4): add each line's quantity to its PO line, then close a PO that
            //is now fully cancelled with nothing received
            poJSON = balance().add(balanceLines());
            if (!"success".equals((String) poJSON.get("result"))) {
                poGRider.rollbackTrans();
                return poJSON;
            }
            poJSON = updatePurchaseOrder(POCancellationStatus.CONFIRMED);
            if (!"success".equals((String) poJSON.get("result"))) {
                poGRider.rollbackTrans();
                return poJSON;
            }

            //kalyptus - 2025.10.10 09:31am
            //Update the inventory for this Cancelled Purchase
            InventoryTransaction loTrans = new InventoryTransaction(poGRider);
            loTrans.PurchaseOrder_Cancellation((String) poMaster.getValue("sTransNox"), (Date) poMaster.getValue("dTransact"), false);

            for (Model loDetail : paDetail) {
                Model_PO_Cancellation_Detail detail = (Model_PO_Cancellation_Detail) loDetail;
                loTrans.addDetail((String) poMaster.getValue("sIndstCdx"), detail.getStockId(), "0", detail.getQuantity(), 0, detail.getUnitPrice());
            }
            loTrans.saveTransaction();

            poJSON = statusChange(poMaster.getTable(),
                    (String) poMaster.getValue("sTransNox"),
                    "ConfirmTransaction",
                    POCancellationStatus.CONFIRMED,
                    false, true);
            if ("error".equals((String) poJSON.get("result"))) {
                poGRider.rollbackTrans();
                return poJSON;
            }

            if (check != null) {
                check.postAuth();
            }
        } catch (SQLException | GuanzonException | CloneNotSupportedException | ParseException ex) {
            Logger.getLogger(PurchaseOrder.class.getName()).log(Level.SEVERE, null, ex);

            poJSON.put("result", "error");
            poJSON.put("message", MiscUtil.getException(ex));
            poGRider.rollbackTrans();
            return poJSON;

        }
        poGRider.commitTrans();

        openTransaction(getMaster().getTransactionNo());
        poJSON = new JSONObject();
        poJSON.put("result", "success");
        poJSON.put("message", "Transaction confirmed successfully.");

        return poJSON;
    }
    
    // =====================================================================
    // WI-0024 (rules section 8, PC-BR-032): attachments. Shown at every
    // status; added, removed or retyped only while an open cancellation is
    // being edited; saved with the cancellation (a saved file is never
    // deleted, removing it makes it inactive).
    // =====================================================================
    static final String ATTACHMENT_NOT_OPEN = "Attachments can be added or removed only while an open cancellation is being edited.";

    private PurchaseOrderAttachments poAttachments;

    protected PurchaseOrderAttachments createAttachments() {
        return new PurchaseOrderAttachments(poGRider, SOURCE_CODE);
    }

    public PurchaseOrderAttachments Attachments() {
        if (poAttachments == null) {
            poAttachments = createAttachments();
        }
        return poAttachments;
    }

    public int getTransactionAttachmentCount() {
        return poAttachments == null ? 0 : poAttachments.getCount();
    }

    public TransactionAttachment TransactionAttachmentList(int fnRow) {
        return Attachments().get(fnRow);
    }

    /** Whether files may be added, removed or retyped now. */
    public JSONObject checkAttachmentChange() {
        int lnMode = getEditMode();
        if (lnMode == EditMode.ADDNEW) {
            return Results.success();
        }
        if (lnMode != EditMode.UPDATE || !POCancellationStatus.OPEN.equals(getMaster().getTransactionStatus())) {
            return Results.error(ATTACHMENT_NOT_OPEN);
        }
        return Results.success();
    }

    /** Loads (and downloads) the saved attachments; a new cancellation has none. */
    public JSONObject loadAttachments() throws SQLException, GuanzonException {
        String lsTransNo = getMaster().getTransactionNo();
        if (getEditMode() == EditMode.ADDNEW || lsTransNo == null || lsTransNo.isEmpty()) {
            Attachments().reset();
            return Results.success();
        }
        return Attachments().load(lsTransNo, getEditMode() == EditMode.UPDATE);
    }

    /** Adds a file already copied to the attachment folder; -1 when it may not be added now. */
    public int addAttachment(String fsFileName) throws SQLException, GuanzonException {
        if (!"success".equals(checkAttachmentChange().get("result")) || fsFileName == null || fsFileName.trim().isEmpty()) {
            return -1;
        }
        return Attachments().add(fsFileName, getMaster().getTransactionNo());
    }

    public JSONObject removeAttachment(int fnRow) {
        JSONObject loJSON = checkAttachmentChange();
        if (!"success".equals(loJSON.get("result"))) {
            return loJSON;
        }
        return Attachments().remove(fnRow);
    }

    public JSONObject setAttachmentType(int fnRow, String fsType) {
        JSONObject loJSON = checkAttachmentChange();
        if (!"success".equals(loJSON.get("result"))) {
            return loJSON;
        }
        if (fnRow < 0 || fnRow >= getTransactionAttachmentCount()) {
            return Results.error("No transaction attachment selected.");
        }
        Attachments().get(fnRow).getModel().setDocumentType(fsType);
        return Results.success();
    }

    /** A new or another cancellation starts without the previous one's attachments. */
    @Override
    protected JSONObject newTransaction() throws CloneNotSupportedException {
        if (poAttachments != null) {
            poAttachments.reset();
        }
        return super.newTransaction();
    }

    @Override
    protected JSONObject openTransaction(String transactionNo) throws CloneNotSupportedException, SQLException, GuanzonException {
        if (poAttachments != null) {
            poAttachments.reset();
        }
        return super.openTransaction(transactionNo);
    }

    /** Saves the changed attachment rows inside the cancellation's DB transaction. */
    @Override
    protected JSONObject saveOthers() {
        if (poAttachments == null || poAttachments.getCount() == 0) {
            return super.saveOthers();
        }
        try {
            return poAttachments.save();
        } catch (SQLException | GuanzonException | CloneNotSupportedException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            return Results.error("Unable to save the attachments: " + MiscUtil.getException(ex));
        }
    }

    /** Transaction_Status_History.sRemarksx holds 128 characters. */
    static String historyRemarks(String fsReason) {
        String lsReason = fsReason.trim();
        return lsReason.length() > 128 ? lsReason.substring(0, 128) : lsReason;
    }

    /**
     * WI-0024 (rules sections 4 and 5, decisions 2, 5, 7): the checks at
     * confirm. A reason in the remarks; every line from the cancellation's PO;
     * the PO still Approved, Posted or Paid. The line quantities are checked
     * against the PO lines when they are added (POCancellationBalance.add).
     */
    JSONObject checkConfirm() throws SQLException {
        if (getMaster().getRemarks() == null || getMaster().getRemarks().trim().isEmpty()) {
            return Results.error("Please enter the reason for the cancellation in the remarks and save it before confirming.");
        }
        String lsOrderNo = getMaster().getSourceNo() == null ? "" : getMaster().getSourceNo().trim();
        if (lsOrderNo.isEmpty()) {
            return Results.error("Purchase order is not set.");
        }
        for (POCancellationBalance.Line loLine : balanceLines()) {
            if (!loLine.isEmpty() && !lsOrderNo.equals(loLine.orderNo)) {
                return Results.error("A cancellation covers one PO: item " + loLine.stockId + " is from PO "
                        + loLine.orderNo + ", not " + lsOrderNo + ".");
            }
        }
        String lsStatus = balance().orderStatus(lsOrderNo);
        if (lsStatus == null) {
            return Results.error("PO " + lsOrderNo + " is not found.");
        }
        if (!POCancellationBalance.isEligible(lsStatus)) {
            return Results.error("PO " + lsOrderNo + " can no longer be cancelled: it is "
                    + POCancellationBalance.statusName(lsStatus) + ". Only an approved, posted or paid PO can.");
        }
        return Results.success();
    }

    /** The PO side of this cancellation (WI-0024). */
    protected POCancellationBalance balance() {
        return new POCancellationBalance(poGRider, poGRider.getBranchCode());
    }

    private static POCancellationBalance.Line balanceLine(Model_PO_Cancellation_Detail foDetail) {
        return new POCancellationBalance.Line(foDetail.getOrderNo(), foDetail.getStockId(), foDetail.getQuantity());
    }

    /** The saved lines of this cancellation, for the PO update. */
    protected List<POCancellationBalance.Line> balanceLines() {
        List<POCancellationBalance.Line> laLines = new ArrayList<>();
        for (Model loDetail : paDetail) {
            laLines.add(balanceLine((Model_PO_Cancellation_Detail) loDetail));
        }
        return laLines;
    }

    /**
     * WI-0024 (rules sections 6 and 7; F4, F5). Confirmed: a PO whose lines are
     * all fully cancelled, with nothing received, is cancelled with remarks naming
     * this cancellation. Cancelled: a PO that this cancellation closed gets its
     * previous status back; any other PO is left alone.
     */
    JSONObject updatePurchaseOrder(String fsStatus) throws CloneNotSupportedException, SQLException, GuanzonException, ParseException {
        POCancellationBalance loBalance = balance();
        String lsCancellationNo = getMaster().getTransactionNo();
        for (String lsOrderNo : POCancellationBalance.orderNos(balanceLines())) {
            boolean lbConfirm = POCancellationStatus.CONFIRMED.equals(fsStatus);
            if (lbConfirm ? !loBalance.isFullyCancelled(lsOrderNo) : !loBalance.wasClosedBy(lsOrderNo, lsCancellationNo)) {
                continue;
            }
            PurchaseOrder loObject = openPurchaseOrder(lsOrderNo);
            if (loObject == null) {
                return poJSON;
            }
            if (lbConfirm) {
                String lsPOStatus = loObject.Master().getTransactionStatus();
                if (PurchaseOrderStatus.CANCELLED.equals(lsPOStatus) || PurchaseOrderStatus.VOID.equals(lsPOStatus)) {
                    continue;
                }
                poJSON = loObject.POCancelTransaction(POCancellationBalance.closingRemarks(lsCancellationNo));
            } else {
                poJSON = loObject.RevertStatus();
            }
            if (!"success".equals((String) poJSON.get("result"))) {
                return poJSON;
            }
        }
        return Results.success();
    }

    /** Opens a PO for its status change; null (and poJSON set) when it cannot. */
    protected PurchaseOrder openPurchaseOrder(String fsOrderNo) throws CloneNotSupportedException, SQLException, GuanzonException {
        PurchaseOrder loObject = new PurchaseOrderControllers(poGRider, logwrapr).PurchaseOrder(getMaster().getIndustryId());
        loObject.InitTransaction();
        poJSON = loObject.OpenTransaction(fsOrderNo);
        return "success".equals((String) poJSON.get("result")) ? loObject : null;
    }
    
    public JSONObject TagPODetail(int EntryNo) throws SQLException, GuanzonException {
        //WI-0024 (F1): adds the line's quantity to the PO line (it used to overwrite it)
        Model_PO_Cancellation_Detail loDetail = (Model_PO_Cancellation_Detail) paDetail.get(EntryNo);
        return balance().add(java.util.Collections.singletonList(balanceLine(loDetail)));
    }

    public JSONObject UnTagPODetail(int EntryNo) throws SQLException, GuanzonException {
        //WI-0024 (F2): deducts the line's quantity from the PO line (it used to set it negative)
        Model_PO_Cancellation_Detail loDetail = (Model_PO_Cancellation_Detail) paDetail.get(EntryNo);
        return balance().deduct(java.util.Collections.singletonList(balanceLine(loDetail)));
    }

    public JSONObject PostTransaction() throws SQLException, GuanzonException, CloneNotSupportedException {
        poJSON = new JSONObject();
        String lsStatus = POCancellationStatus.POSTED;

        if (getEditMode() != EditMode.UPDATE
                && getEditMode() != EditMode.READY) {
            poJSON.put("result", "error");
            poJSON.put("message", "Invalid Edit Mode.");
            return poJSON;
        }

        MatrixAuthChecker check = null;

        if (!pbWthParent) {
            //validator
            poJSON = isEntryOkay(lsStatus);
            if (!"success".equals((String) poJSON.get("result"))) {
                return poJSON;
            }

            //get the matrix return from isEntryOkey
            JSONArray loMatrix = (JSONArray) poJSON.get("matrix");

            //Check if there is a authorization request
            if (loMatrix != null) {
                //initialized MatrixAuthChecker object
                check = new MatrixAuthChecker(poGRider, SOURCE_CODE, getMaster().getTransactionNo());
                //load the current autorization matrix request
                poJSON = check.loadAuth();

                //check if loading is okey
                if (!"success".equals((String) poJSON.get("result"))) {
                    return poJSON;
                }

                //check if authorization request is already approved by all authorizing personnel
                if (!check.isAuthOkay()) {
                    //check if authorization request allows system approval
                    if (!check.isAllowSys()) {
                        //extract the JSONObject from JSONArray
                        JSONObject loJson = (JSONObject) loMatrix.get(0);

                        //check if current user is authorized to approved this transaction
                        poJSON = MatrixAuth.authorize(poGRider, check, (String) loJson.get("sAuthType"), poGRider.getUserID());

                        //If not authorized/request system approval
                        if (!"success".equalsIgnoreCase((String) poJSON.get("result"))) {
                            poJSON = ShowDialogFX.getUserApproval(poGRider);
                            if ("error".equals((String) poJSON.get("result"))) {
                                return poJSON;
                            }

                            //check if approving officer is authorized
                            String lsUserIDxx = poJSON.get("sUserIDxx").toString();
                            //check if current user is authorized to approved this transaction
                            poJSON = MatrixAuth.authorize(poGRider, check, (String) loJson.get("sAuthType"), lsUserIDxx);
                            //user is not authorized
                            if (!"success".equalsIgnoreCase((String) poJSON.get("result"))) {
                                return poJSON;
                            }
                        }
                    }

                    //check if authorization request is already approved by all authorizing personnel
                    if (!check.isAuthOkay()) {
                        //check  the user level again then if he/she allow to approve
                        poGRider.beginTrans("UPDATE STATUS", "Post Transaction", SOURCE_CODE, getMaster().getTransactionNo());

                        lsStatus = Character.toString((char) (64 + Integer.parseInt(lsStatus)));
                        poJSON = statusChange(poMaster.getTable(), (String) poMaster.getValue("sTransNox"), "Post Transaction", lsStatus, false, true);
                        if (!"success".equals((String) poJSON.get("result"))) {
                            poGRider.rollbackTrans();
                            return poJSON;
                        }

                        poGRider.commitTrans();

                        poJSON.put("result", "matrix");
                        return poJSON;
                    }
                }
            } //there are no authorization event request
            else {
                //Replaced script above by calling of method Arsiela 10-15-2025 09:25:01
                poJSON = seekApproval();
                if ("error".equalsIgnoreCase((String) poJSON.get("result"))) {
                    return poJSON;
                }
            }
        }

        poMaster.setValue("sReceived", poGRider.Encrypt(poGRider.getUserID()));
        if (!psApprovalUser.isEmpty()) {
            poMaster.setValue("sApproved", poGRider.Encrypt(psApprovalUser));
        }

        poGRider.beginTrans("UPDATE STATUS", "PostTransaction", SOURCE_CODE, getMaster().getTransactionNo());

        poJSON = SaveTransaction();
        if ("error".equals((String) poJSON.get("result"))) {
            return poJSON;
        }

        poJSON = statusChange(poMaster.getTable(),
                (String) poMaster.getValue("sTransNox"),
                "PostTransaction",
                POCancellationStatus.POSTED,
                false, true);
        if ("error".equals((String) poJSON.get("result"))) {
            poGRider.rollbackTrans();
            return poJSON;
        }

        if (check != null) {
            check.postAuth();
        }

        poGRider.commitTrans();

        openTransaction(getMaster().getTransactionNo());
        poJSON = new JSONObject();
        poJSON.put("result", "success");
        poJSON.put("message", "Transaction posted successfully.");

        return poJSON;
    }

    /** WI-0024 (rules section 7): a reason is required; use CancelTransaction(reason). */
    public JSONObject CancelTransaction() throws SQLException, GuanzonException, CloneNotSupportedException {
        return CancelTransaction(null);
    }

    /**
     * Cancels (reverses) a confirmed cancellation, with the reason (rules
     * section 7). The reason is kept in the status history.
     */
    public JSONObject CancelTransaction(String fsReason) throws SQLException, GuanzonException, CloneNotSupportedException {
        if (fsReason == null || fsReason.trim().isEmpty()) {
            return Results.error("Please enter the reason for the cancellation.");
        }
        poJSON = new JSONObject();

        String lsStatus = POCancellationStatus.CANCELLED;

        if (getEditMode() != EditMode.READY) {
            poJSON.put("result", "error");
            poJSON.put("message", "Invalid Edit Mode");
            return poJSON;
        }

        //WI-0024 (section 7): only a confirmed cancellation is cancelled (reversed)
        if (!POCancellationStatus.CONFIRMED.equals(getMaster().getTransactionStatus())) {
            return Results.error("Only a confirmed cancellation can be cancelled.");
        }

        MatrixAuthChecker check = null;

        if (!pbWthParent) {
            //validator
            poJSON = isEntryOkay(lsStatus);
            if (!"success".equals((String) poJSON.get("result"))) {
                return poJSON;
            }

            //get the matrix return from isEntryOkey
            JSONArray loMatrix = (JSONArray) poJSON.get("matrix");

            //Check if there is a authorization request
            if (loMatrix != null) {
                //initialized MatrixAuthChecker object
                check = new MatrixAuthChecker(poGRider, SOURCE_CODE, getMaster().getTransactionNo());
                //load the current autorization matrix request
                poJSON = check.loadAuth();

                //check if loading is okey
                if (!"success".equals((String) poJSON.get("result"))) {
                    return poJSON;
                }

                //check if authorization request is already approved by all authorizing personnel
                if (!check.isAuthOkay()) {
                    //check if authorization request allows system approval
                    if (!check.isAllowSys()) {
                        //extract the JSONObject from JSONArray
                        JSONObject loJson = (JSONObject) loMatrix.get(0);

                        //check if current user is authorized to approved this transaction
                        poJSON = MatrixAuth.authorize(poGRider, check, (String) loJson.get("sAuthType"), poGRider.getUserID());

                        //If not authorized/request system approval
                        if (!"success".equalsIgnoreCase((String) poJSON.get("result"))) {
                            poJSON = ShowDialogFX.getUserApproval(poGRider);
                            if ("error".equals((String) poJSON.get("result"))) {
                                return poJSON;
                            }

                            //check if approving officer is authorized
                            String lsUserIDxx = poJSON.get("sUserIDxx").toString();
                            //check if current user is authorized to approved this transaction
                            poJSON = MatrixAuth.authorize(poGRider, check, (String) loJson.get("sAuthType"), lsUserIDxx);
                            //user is not authorized
                            if (!"success".equalsIgnoreCase((String) poJSON.get("result"))) {
                                return poJSON;
                            }
                        }
                    }

                    //check if authorization request is already approved by all authorizing personnel
                    if (!check.isAuthOkay()) {
                        //check  the user level again then if he/she allow to approve
                        poGRider.beginTrans("UPDATE STATUS", "Cancel Transaction", SOURCE_CODE, getMaster().getTransactionNo());

                        lsStatus = Character.toString((char) (64 + Integer.parseInt(lsStatus)));
                        poJSON = statusChange(poMaster.getTable(), (String) poMaster.getValue("sTransNox"), "Cancel Transaction", lsStatus, false, true);
                        if (!"success".equals((String) poJSON.get("result"))) {
                            poGRider.rollbackTrans();
                            return poJSON;
                        }

                        poGRider.commitTrans();

                        poJSON.put("result", "matrix");
                        return poJSON;
                    }
                }
            } //there are no authorization event request
            else {
                //Replaced script above by calling of method Arsiela 10-15-2025 09:25:01
                poJSON = seekApproval();
                if ("error".equalsIgnoreCase((String) poJSON.get("result"))) {
                    return poJSON;
                }
            }
        }

        poGRider.beginTrans("UPDATE STATUS", "CancelTransaction", SOURCE_CODE, getMaster().getTransactionNo());
        
        try {
            //WI-0024 (F3, F5): give each line's quantity back to its PO line, then put back
            //only a PO that this cancellation closed
            poJSON = balance().deduct(balanceLines());
            if (!"success".equals((String) poJSON.get("result"))) {
                poGRider.rollbackTrans();
                return poJSON;
            }
            poJSON = updatePurchaseOrder(POCancellationStatus.CANCELLED);
            if (!"success".equals((String) poJSON.get("result"))) {
                poGRider.rollbackTrans();
                return poJSON;
            }
        } catch (SQLException | GuanzonException | CloneNotSupportedException | ParseException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            poGRider.rollbackTrans();
            return Results.error(MiscUtil.getException(ex));
        }

        //kalyptus - 2025.10.10 09:31am
        //Update the inventory for this Cancelled Purchase
        InventoryTransaction loTrans = new InventoryTransaction(poGRider);
        loTrans.PurchaseOrder_Cancellation((String) poMaster.getValue("sTransNox"), (Date) poMaster.getValue("dTransact"), true);

        for (Model loDetail : paDetail) {
            Model_PO_Cancellation_Detail detail = (Model_PO_Cancellation_Detail) loDetail;
            loTrans.addDetail((String) poMaster.getValue("sIndstCdx"), detail.getStockId(), "0", detail.getQuantity(), 0, detail.getUnitPrice());
        }
        loTrans.saveTransaction();

        poJSON = statusChange(poMaster.getTable(),
                (String) poMaster.getValue("sTransNox"),
                historyRemarks(fsReason),
                POCancellationStatus.CANCELLED,
                false, true);
        if ("error".equals((String) poJSON.get("result"))) {
            poGRider.rollbackTrans();
            return poJSON;
        }

        if (check != null) {
            check.postAuth();
        }

        poGRider.commitTrans();

        openTransaction(getMaster().getTransactionNo());
        poJSON = new JSONObject();
        poJSON.put("result", "success");
        poJSON.put("message", "Transaction cancelled successfully.");

        return poJSON;
    }

    public JSONObject VoidTransaction() throws SQLException, GuanzonException, CloneNotSupportedException {
        poJSON = new JSONObject();
        String lsStatus = POCancellationStatus.VOID;

        if (getEditMode() != EditMode.READY) {
            poJSON.put("result", "error");
            poJSON.put("message", "Invalid Edit Mode.");
            return poJSON;
        }

        //WI-0024 (PC-BR-025): only an open cancellation is voided
        if (!POCancellationStatus.OPEN.equals(getMaster().getTransactionStatus())) {
            return Results.error("Only an open cancellation can be voided.");
        }

        MatrixAuthChecker check = null;

        if (!pbWthParent) {
            //validator
            poJSON = isEntryOkay(lsStatus);
            if (!"success".equals((String) poJSON.get("result"))) {
                return poJSON;
            }

            //get the matrix return from isEntryOkey
            JSONArray loMatrix = (JSONArray) poJSON.get("matrix");

            //Check if there is a authorization request
            if (loMatrix != null) {
                //initialized MatrixAuthChecker object
                check = new MatrixAuthChecker(poGRider, SOURCE_CODE, getMaster().getTransactionNo());
                //load the current autorization matrix request
                poJSON = check.loadAuth();

                //check if loading is okey
                if (!"success".equals((String) poJSON.get("result"))) {
                    return poJSON;
                }

                //check if authorization request is already approved by all authorizing personnel
                if (!check.isAuthOkay()) {
                    //check if authorization request allows system approval
                    if (!check.isAllowSys()) {
                        //extract the JSONObject from JSONArray
                        JSONObject loJson = (JSONObject) loMatrix.get(0);

                        //check if current user is authorized to approved this transaction
                        poJSON = MatrixAuth.authorize(poGRider, check, (String) loJson.get("sAuthType"), poGRider.getUserID());

                        //If not authorized/request system approval
                        if (!"success".equalsIgnoreCase((String) poJSON.get("result"))) {
                            poJSON = ShowDialogFX.getUserApproval(poGRider);
                            if ("error".equals((String) poJSON.get("result"))) {
                                return poJSON;
                            }

                            //check if approving officer is authorized
                            String lsUserIDxx = poJSON.get("sUserIDxx").toString();
                            //check if current user is authorized to approved this transaction
                            poJSON = MatrixAuth.authorize(poGRider, check, (String) loJson.get("sAuthType"), lsUserIDxx);
                            //user is not authorized
                            if (!"success".equalsIgnoreCase((String) poJSON.get("result"))) {
                                return poJSON;
                            }
                        }
                    }

                    //check if authorization request is already approved by all authorizing personnel
                    if (!check.isAuthOkay()) {
                        //check  the user level again then if he/she allow to approve
                        poGRider.beginTrans("UPDATE STATUS", "Void Transaction", SOURCE_CODE, getMaster().getTransactionNo());

                        lsStatus = Character.toString((char) (64 + Integer.parseInt(lsStatus)));
                        poJSON = statusChange(poMaster.getTable(), (String) poMaster.getValue("sTransNox"), "Void Transaction", lsStatus, false, true);
                        if (!"success".equals((String) poJSON.get("result"))) {
                            poGRider.rollbackTrans();
                            return poJSON;
                        }

                        poGRider.commitTrans();

                        poJSON.put("result", "matrix");
                        return poJSON;
                    }
                }
            } //there are no authorization event request
            else {
                //Replaced script above by calling of method Arsiela 10-15-2025 09:25:01
                poJSON = seekApproval();
                if ("error".equalsIgnoreCase((String) poJSON.get("result"))) {
                    return poJSON;
                }
            }
        }

//        //validator
//        poJSON = isEntryOkay(POCancellationStatus.VOID);
//        if ("error".equals((String) poJSON.get("result"))) {
//            return poJSON;
//        }
        poGRider.beginTrans("UPDATE STATUS", "VoidTransaction", SOURCE_CODE, getMaster().getTransactionNo());

        //WI-0024 (F2): an open cancellation never changed the PO, so voiding it gives nothing back

        poJSON = statusChange(poMaster.getTable(),
                (String) poMaster.getValue("sTransNox"),
                "VoidTransaction",
                POCancellationStatus.VOID,
                false, true);
        if ("error".equals((String) poJSON.get("result"))) {
            poGRider.rollbackTrans();
            return poJSON;
        }

        if (check != null) {
            check.postAuth();
        }

        poGRider.commitTrans();

        openTransaction(getMaster().getTransactionNo());
        poJSON = new JSONObject();
        poJSON.put("result", "success");
        poJSON.put("message", "Transaction voided successfully.");

        return poJSON;
    }

    public JSONObject searchTransaction(String value, boolean byCode, boolean byExact) {
        try {
            String lsSQL = SQL_BROWSE;

            lsSQL = MiscUtil.addCondition(lsSQL, "LEFT(a.sTransNox,4) = " + SQLUtil.toSQL(poGRider.getBranchCode()));

            String lsCondition = "";
            if (psTranStat != null) {
                if (this.psTranStat.length() > 1) {
                    for (int lnCtr = 0; lnCtr <= this.psTranStat.length() - 1; lnCtr++) {
                        lsCondition = lsCondition + ", " + SQLUtil.toSQL(Character.toString(this.psTranStat.charAt(lnCtr)));
                    }
                    lsCondition = "a.cTranStat IN (" + lsCondition.substring(2) + ")";
                } else {
                    lsCondition = "a.cTranStat = " + SQLUtil.toSQL(this.psTranStat);
                }
                lsSQL = MiscUtil.addCondition(lsSQL, lsCondition);
            }

            if (!psIndustryCode.isEmpty()) {
                lsSQL = MiscUtil.addCondition(lsSQL, "a.sIndstCdx = " + SQLUtil.toSQL(psIndustryCode));
            }

            if (!psCategorCD.isEmpty()) {
                lsSQL = MiscUtil.addCondition(lsSQL, "a.sCategrCd = " + SQLUtil.toSQL(psCategorCD));
            }
            poJSON = ShowDialogFX.Search(poGRider,
                    lsSQL,
                    value,
                    "Transaction No»Reference No»Supplier»Date",
                    "sTransNox»sReferNox»sCompnyNm»dTransact",
                    "a.sTransNox»c.sReferNox»b.sCompnyNm»a.dTransact",
                    byExact ? (byCode ? 0 : 1) : 2);

            if (poJSON != null) {
                if ("error".equals((String) poJSON.get("result"))) {
                    return poJSON;
                }
                return openTransaction((String) poJSON.get("sTransNox"));

            } else {
                poJSON = new JSONObject();
                poJSON.put("result", "error");
                poJSON.put("message", "No record loaded.");
                return poJSON;

            }
        } catch (CloneNotSupportedException | SQLException | GuanzonException ex) {
            poJSON = new JSONObject();
            poJSON.put("result", "error");
            poJSON.put("message", "No record loaded. " + ex.getMessage());
            return poJSON;
        }
    }

    public JSONObject searchDetailByPO(int row, String value, boolean byCode) throws SQLException, GuanzonException, CloneNotSupportedException {
        Model_PO_Detail loBrowse = new PurchaseOrderModels(poGRider).PurchaseOrderDetails();
        loBrowse.initialize();
        String lsSQL = POCancellationRecords.PurchaseOrder();
        if (getMaster().getSourceNo() == null || getMaster().getSourceNo().isEmpty()) {
            poJSON = new JSONObject();
            poJSON.put("result", "error");
            poJSON.put("message", "No Reference loaded.");
            return poJSON;
        }

        if (!psIndustryCode.isEmpty()) {
            lsSQL = MiscUtil.addCondition(lsSQL, "a.sIndstCdx = " + SQLUtil.toSQL(psIndustryCode));
        }

        if (!psCategorCD.isEmpty()) {
            lsSQL = MiscUtil.addCondition(lsSQL, "a.sCategrCd = " + SQLUtil.toSQL(psCategorCD));
        }

        if (getMaster().getSourceNo() == null || getMaster().getSourceNo().isEmpty()) {
            poJSON = new JSONObject();
            poJSON = searchTransactionOrder("", true, true);
            if ("error".equals((String) poJSON.get("result"))) {
                return poJSON;
            }
            return poJSON;
        }

        if (!getMaster().getSourceNo().isEmpty()) {
            lsSQL = MiscUtil.addCondition(lsSQL, " a.sTransNox = " + SQLUtil.toSQL(getMaster().getSourceNo()));
        }

        lsSQL = MiscUtil.addCondition(lsSQL, POCancellationBalance.eligibleCondition("a.cTranStat"));
        lsSQL = MiscUtil.addCondition(lsSQL, POCancellationBalance.ownBranchCondition("a.sBranchCd", poGRider.getBranchCode()));
        lsSQL = MiscUtil.addCondition(lsSQL, "(b.nReceived + b.nCancelld) < b.nQuantity  ");

        poJSON = new JSONObject();
        poJSON = ShowDialogFX.Search(poGRider,
                lsSQL,
                value,
                "Stock ID»Barcode»Description»Brand»Model»Color",
                "a.sStockIDx»sBarCodex»xDescript»xBrandNme»xModelNme»xColorNme",
                "a.sStockIDx»sBarCodex»d.sDescript»e.sDescript»f.sDescript»g.sDescript",
                byCode ? 1 : 2);

        if (poJSON != null) {
            //WI-0024 (F8): open the picked PO line; openRecord(sTransNox) loaded the PO's first line
            poJSON = loBrowse.openRecordByReference((String) this.poJSON.get("sTransNox"), this.poJSON.get("sStockIDx"));

            if ("success".equals((String) poJSON.get("result"))) {
                for (int lnExisting = 0; lnExisting <= paDetail.size() - 1; lnExisting++) {
                    Model_PO_Cancellation_Detail loExisting = (Model_PO_Cancellation_Detail) paDetail.get(lnExisting);
                    if (loExisting.getStockId() != null) {
                        if (loExisting.getStockId().equals(loBrowse.getStockID())) {
                            poJSON = new JSONObject();
                            poJSON.put("result", "error");
                            poJSON.put("message", "Selected Inventory is already exist!");
                            return poJSON;
                        }
                    }
                }

                this.poJSON = new JSONObject();
                this.poJSON.put("result", "success");
                getDetail(row).setOrderNo(loBrowse.getTransactionNo());
                getDetail(row).setStockId(loBrowse.getStockID());
                return poJSON;
            }

        }
        this.poJSON = new JSONObject();
        this.poJSON.put("result", "error");
        this.poJSON.put("message", "No record loaded.");
        return this.poJSON;

    }

    public JSONObject searchTransactionOrder(String value, boolean byCode, boolean byExact) throws SQLException, GuanzonException, CloneNotSupportedException {
        Model_PO_Master loBrowse = new PurchaseOrderModels(poGRider).PurchaseOrderMaster();

        String lsSQL = POCancellationRecords.PurchaseOrder();
        if (!psIndustryCode.isEmpty()) {
            lsSQL = MiscUtil.addCondition(lsSQL, "a.sIndstCdx = " + SQLUtil.toSQL(psIndustryCode));
        }

        if (!psCategorCD.isEmpty()) {
            lsSQL = MiscUtil.addCondition(lsSQL, "a.sCategrCd = " + SQLUtil.toSQL(psCategorCD));
        }

        lsSQL = MiscUtil.addCondition(lsSQL, POCancellationBalance.eligibleCondition("a.cTranStat"));
        lsSQL = MiscUtil.addCondition(lsSQL, POCancellationBalance.ownBranchCondition("a.sBranchCd", poGRider.getBranchCode()));
        lsSQL = MiscUtil.addCondition(lsSQL, "(b.nReceived + b.nCancelld) < b.nQuantity  ");

        poJSON = ShowDialogFX.Search(poGRider,
                lsSQL,
                value,
                "Transaction No»Refernce No»Destination",
                "sTransNox»sReferNox»xDestinat",
                "a.sTransNox»a.sReferNox»c.sBranchNm",
                byExact ? (byCode ? 0 : 1) : 2);

        if (poJSON != null) {
            //WI-0024 (F7): open the picked PO (it was opened by its branch code, so it never loaded)
            poJSON = loBrowse.openRecord((String) this.poJSON.get("sTransNox"));

            if ("success".equals((String) poJSON.get("result"))) {
                getMaster().setSourceNo(loBrowse.getTransactionNo());
                replaceDetail(loBrowse.getTransactionNo());
                this.poJSON = new JSONObject();
                this.poJSON.put("result", "success");
                return poJSON;
            }

        }
        this.poJSON = new JSONObject();
        this.poJSON.put("result", "error");
        this.poJSON.put("message", "No record loaded.");
        return this.poJSON;

    }

    public JSONObject loadPurchaseOrderList(String fsColumn, String fsValue)
            throws SQLException, GuanzonException, CloneNotSupportedException {

//        if (getMaster().getIndustryId() == null
//                || getMaster().getIndustryId().isEmpty()) {
//            poJSON.put("result", "error");
//            poJSON.put("message", "No industry is set.");
//            return poJSON;
//        }
        paPurchaseOrder.clear();
        initSQL();
        String lsSQL = POCancellationRecords.PurchaseOrder();

        if (!psIndustryCode.isEmpty()) {
            lsSQL = MiscUtil.addCondition(lsSQL, "a.sIndstCdx = " + SQLUtil.toSQL(psIndustryCode));
        }
        if (!psCategorCD.isEmpty()) {
            lsSQL = MiscUtil.addCondition(lsSQL, "a.sCategrCd = " + SQLUtil.toSQL(psCategorCD));
        }

        lsSQL = MiscUtil.addCondition(lsSQL, POCancellationBalance.eligibleCondition("a.cTranStat"));
        lsSQL = MiscUtil.addCondition(lsSQL, POCancellationBalance.ownBranchCondition("a.sBranchCd", poGRider.getBranchCode()));
        lsSQL = MiscUtil.addCondition(lsSQL, "(b.nReceived + b.nCancelld) < b.nQuantity  ");
        if (!fsColumn.isEmpty() && !fsValue.isEmpty()) {
            lsSQL = MiscUtil.addCondition(lsSQL, fsColumn + " LIKE" + SQLUtil.toSQL(fsValue));
        }

        ResultSet loRS = poGRider.executeQuery(lsSQL);

        if (MiscUtil.RecordCount(loRS)
                <= 0) {
            poJSON.put("result", "error");
            poJSON.put("message", "No record found.");
            return poJSON;
        }
        Set<String> processedTrans = new HashSet<>();

        while (loRS.next()) {
            String transNo = loRS.getString("sTransNox");

            // Skip if we already processed this transaction number
            if (processedTrans.contains(transNo)) {
                continue;
            }

            Model_PO_Master loObject
                    = new PurchaseOrderModels(poGRider).PurchaseOrderMaster();

            poJSON = loObject.openRecord(transNo);

            if ("success".equals((String) poJSON.get("result"))) {
                paPurchaseOrder.add((Model) loObject);

                // Mark this transaction as processed
                processedTrans.add(transNo);
            } else {
                return poJSON;
            }
        }

        poJSON = new JSONObject();
        poJSON.put("result", "success");
        return poJSON;
    }

    private PurchaseOrder getPurchaseOrder(String transactionNo)
            throws GuanzonException, SQLException, CloneNotSupportedException {
        PurchaseOrder loSubClass = new PurchaseOrderControllers(poGRider, null).PurchaseOrder(getMaster().getIndustryId());
        loSubClass.InitTransaction();
        loSubClass.OpenTransaction(transactionNo);

        if ("error".equals((String) poJSON.get("result"))) {
            return null;
        }

        return loSubClass;
    }

    public JSONObject replaceDetail(String fsPOTransaction)
            throws GuanzonException, CloneNotSupportedException, SQLException {
        poJSON = new JSONObject();
        Model_PO_Cancellation_Detail loDetail;
        //check if PO already in Detail
        for (int lnDetail = 0; lnDetail <= paDetail.size() - 1; lnDetail++) {
            loDetail = (Model_PO_Cancellation_Detail) paDetail.get(lnDetail);
            if (loDetail.getOrderNo() != null) {
                if (loDetail.getOrderNo().equals(fsPOTransaction)) {
                    poJSON.put("result", "success");
                    poJSON.put("message", "Purchase Order is Already added! ");
                    return poJSON;
                }

            }

        }
        paDetail.clear();
        loDetail = new POModels(poGRider).POCancellationDetail();
        loDetail.newRecord();
        loDetail.setTransactionNo(getMaster().getTransactionNo());
        loDetail.setEntryNo(1);
        paDetail.add(loDetail);
        //clone detail to po cancellation
        PurchaseOrder loPurchase = getPurchaseOrder(fsPOTransaction);

        if (loPurchase != null) {
            for (int lnCtr = 0; lnCtr < loPurchase.getDetailCount(); lnCtr++) {
                loDetail = getDetail(lnCtr + 1);
                //clone only unserved
                if (Double.valueOf(String.valueOf(loPurchase.Detail(lnCtr).getQuantity()))
                        > Double.valueOf(String.valueOf(loPurchase.Detail(lnCtr).getCancelledQuantity())) + Double.valueOf(String.valueOf(loPurchase.Detail(lnCtr).getReceivedQuantity()))) {

                    loDetail.setOrderNo(loPurchase.Master().getTransactionNo());

                    loDetail.setStockId(loPurchase.Detail(lnCtr).getStockID());
                    loDetail.setUnitPrice(Double.valueOf(String.valueOf(loPurchase.Detail(lnCtr).getUnitPrice())));
                    //WI-0024 (PC-SF-005): the cancel quantity defaults to the full outstanding quantity
                    loDetail.setQuantity(POCancellationBalance.outstanding(loPurchase.Detail(lnCtr).getQuantity(),
                            loPurchase.Detail(lnCtr).getReceivedQuantity(), loPurchase.Detail(lnCtr).getCancelledQuantity()));
                }
            }
            getMaster().setSourceNo(loPurchase.Master().getTransactionNo());
            getMaster().setSupplierID(loPurchase.Master().getSupplierID());
            //WI-0024 (PC-BR-004): company, category and industry come from the PO
            copyHeader(loPurchase.Master().getCompanyID(), loPurchase.Master().getCategoryCode(), loPurchase.Master().getIndustryID());
        } else {
            poJSON.put("result", "error");
            poJSON.put("message", "Unable to Retrieve Detail");
            return poJSON;
        }
        poJSON.put("result", "success");
//        poJSON.put("message", "Detail added successfully.");
        return poJSON;
    }

    /** Copies the PO's company, category and industry; a blank value keeps the current one. */
    void copyHeader(String fsCompanyID, String fsCategory, String fsIndustryID) {
        if (fsCompanyID != null && !fsCompanyID.trim().isEmpty()) {
            getMaster().setCompanyID(fsCompanyID);
        }
        if (fsCategory != null && !fsCategory.trim().isEmpty()) {
            getMaster().setCategory(fsCategory);
        }
        if (fsIndustryID != null && !fsIndustryID.trim().isEmpty()) {
            getMaster().setIndustryId(fsIndustryID);
        }
    }

    public JSONObject replaceDetail(int fnPOTransaction)
            throws CloneNotSupportedException, SQLException, GuanzonException {
        Model_PO_Master loPurchase = (Model_PO_Master) paPurchaseOrder.get(fnPOTransaction);
        return replaceDetail(loPurchase.getTransactionNo());
    }

    public JSONObject retrieveDetail()
            throws GuanzonException, CloneNotSupportedException, SQLException {
        poJSON = new JSONObject();

        // clone detail from Purchase Order
        PurchaseOrder loPurchase = getPurchaseOrder(getMaster().getSourceNo());
        if (loPurchase != null) {

            for (int lnCtr = 0; lnCtr < loPurchase.getDetailCount(); lnCtr++) {
                //unserved only
                if (Double.valueOf(String.valueOf(loPurchase.Detail(lnCtr).getQuantity()))
                        > Double.valueOf(String.valueOf(loPurchase.Detail(lnCtr).getCancelledQuantity())) + Double.valueOf(String.valueOf(loPurchase.Detail(lnCtr).getReceivedQuantity()))) {
                    String lsStockId = loPurchase.Detail(lnCtr).getStockID();
                    boolean lbExists = false;

                    // 🔎 check if already exists in current transfer
                    for (int lnRowDetail = 1; lnRowDetail <= getDetailCount(); lnRowDetail++) {
                        Model_PO_Cancellation_Detail loExistDetail = getDetail(lnRowDetail);
                        if (loExistDetail.getStockId() != null && loExistDetail.getStockId().equals(lsStockId)) {
                            lbExists = true;
                            break;
                        }
                    }

                    if (!lbExists) {
                        // 🆕 add new detail
                        int lnNewRow = getDetailCount() + 1;

                        Model_PO_Cancellation_Detail loNewDetail = getDetail(lnNewRow);
                        if (loNewDetail.getStockId() != null) {
                            if (!loNewDetail.getStockId().isEmpty()) {

                                lnNewRow = lnNewRow + 1;
                            }
                        }

                        loNewDetail.setOrderNo(loPurchase.Master().getTransactionNo());
                        loNewDetail.setStockId(lsStockId);
                        //WI-0024 (rules section 4): the unit price is the PO line's (it was the item's current cost).
                        //NOTE kept: a line added back here starts at quantity 0, as before.
                        loNewDetail.setUnitPrice(Double.valueOf(String.valueOf(loPurchase.Detail(lnCtr).getUnitPrice())));
                    }
                }
            }
        } else {
            poJSON.put("result", "error");
//            poJSON.put("message", "Unable to Retrieve Detail");
            return poJSON;
        }

        poJSON.put(
                "result", "success");
        // poJSON.put("message", "Detail added successfully.");
        return poJSON;
    }

    public JSONObject loadTransactionListConfirmation(String value, String column)
            throws SQLException, GuanzonException, CloneNotSupportedException {

        paMaster.clear();
        initSQL();
        String lsSQL = SQL_BROWSE;

        if (value != null && !value.isEmpty()) {
            //sTransNox/dTransact/dSchedule
            lsSQL = MiscUtil.addCondition(lsSQL, column + " LIKE " + SQLUtil.toSQL(value + "%"));
        }
        String lsCondition = "";
        if (psTranStat != null) {
            if (this.psTranStat.length() > 1) {
                for (int lnCtr = 0; lnCtr <= this.psTranStat.length() - 1; lnCtr++) {
                    lsCondition = lsCondition + ", " + SQLUtil.toSQL(Character.toString(this.psTranStat.charAt(lnCtr)));
                }
                lsCondition = "a.cTranStat IN (" + lsCondition.substring(2) + ")";
            } else {
                lsCondition = "a.cTranStat = " + SQLUtil.toSQL(this.psTranStat);
            }
            lsSQL = MiscUtil.addCondition(lsSQL, lsCondition);
        }

        if (!psIndustryCode.isEmpty()) {
            lsSQL = MiscUtil.addCondition(lsSQL, "a.sIndstCdx = " + SQLUtil.toSQL(psIndustryCode));
        }

        if (!psCategorCD.isEmpty()) {
            lsSQL = MiscUtil.addCondition(lsSQL, "a.sCategrCd = " + SQLUtil.toSQL(psCategorCD));
        }

        lsSQL = MiscUtil.addCondition(lsSQL, "LEFT(a.sTransNox,4) =" + SQLUtil.toSQL(poGRider.getBranchCode()));
        ResultSet loRS = poGRider.executeQuery(lsSQL);

        if (MiscUtil.RecordCount(loRS)
                <= 0) {
            poJSON.put("result", "error");
            poJSON.put("message", "No record found.");
            return poJSON;
        }

        while (loRS.next()) {
            Model_PO_Cancellation_Master loObject = new POModels(poGRider).POCancellationMaster();
            poJSON = loObject.openRecord(loRS.getString("sTransNox"));

            if ("success".equals((String) poJSON.get("result"))) {
                paMaster.add((Model) loObject);
            } else {
                return poJSON;
            }
        }

        poJSON = new JSONObject();
        poJSON.put("result", "success");
        return poJSON;
    }

    public void ShowStatusHistory() throws SQLException, GuanzonException, Exception{
        CachedRowSet crs = getStatusHistory();
        
        crs.beforeFirst();
        
        while(crs.next()){
            switch (crs.getString("cRefrStat")){
                case "":
                    crs.updateString("cRefrStat", "-");
                    break;
                case POCancellationStatus.OPEN:
                    crs.updateString("cRefrStat", "OPEN");
                    break;
                case POCancellationStatus.CONFIRMED:
                    crs.updateString("cRefrStat", "CONFIRMED");
                    break;
                case POCancellationStatus.POSTED:
                    crs.updateString("cRefrStat", "POSTED");
                    break;
                case POCancellationStatus.CANCELLED:
                    crs.updateString("cRefrStat", "CANCELLED");
                    break;
                case POCancellationStatus.VOID:
                    crs.updateString("cRefrStat", "VOID");
                    break;
                default:
                    char ch = crs.getString("cRefrStat").charAt(0);
                    String stat = String.valueOf((int) ch - 64);
                    
                    switch (stat){
                        case POCancellationStatus.OPEN:
                            crs.updateString("cRefrStat", "OPEN");
                            break;
                        case POCancellationStatus.CONFIRMED:
                            crs.updateString("cRefrStat", "CONFIRMED");
                            break;
                        case POCancellationStatus.POSTED:
                            crs.updateString("cRefrStat", "POSTED");
                            break;
                        case POCancellationStatus.CANCELLED:
                            crs.updateString("cRefrStat", "CANCELLED");
                            break;
                        case POCancellationStatus.VOID:
                            crs.updateString("cRefrStat", "VOID");
                            break;
                    }
            }
            crs.updateRow(); 
        }
        
        JSONObject loJSON  = getEntryBy();
        String entryBy = "";
        String entryDate = "";
        
        if ("success".equals((String) loJSON.get("result"))){
            entryBy = (String) loJSON.get("sCompnyNm");
            entryDate = (String) loJSON.get("sEntryDte");
        }
        
        showStatusHistoryUI("Purchase Order Cancellation", (String) poMaster.getValue("sTransNox"), entryBy, entryDate, crs);
    }
    
    public JSONObject getEntryBy() throws SQLException, GuanzonException {
        poJSON = new JSONObject();
        String lsEntry = "";
        String lsEntryDate = "";
        String lsSQL =  " SELECT b.sModified, b.dModified " 
                        + " FROM "+poMaster.getTable()+" a "
                        + " LEFT JOIN xxxAuditLogMaster b ON b.sSourceNo = a.sTransNox AND b.sEventNme LIKE 'ADD%NEW' AND b.sRemarksx = " + SQLUtil.toSQL(poMaster.getTable());
        lsSQL = MiscUtil.addCondition(lsSQL, " a.sTransNox =  " + SQLUtil.toSQL( (String) poMaster.getValue("sTransNox"))) ;
        lsSQL = lsSQL + " ORDER BY b.dModified DESC ";
        ResultSet loRS = poGRider.executeQuery(lsSQL);
        try {
          if (MiscUtil.RecordCount(loRS) > 0L) {
            if (loRS.next()) {
                if(loRS.getString("sModified") != null && !"".equals(loRS.getString("sModified"))){
                    if(loRS.getString("sModified").length() > 10){
                        lsEntry = getSysUser(poGRider.Decrypt(loRS.getString("sModified"))); 
                    } else {
                        lsEntry = getSysUser(loRS.getString("sModified")); 
                    }
                    // Get the LocalDateTime from your result set
                    LocalDateTime dModified = loRS.getObject("dModified", LocalDateTime.class);
                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MM-dd-yyyy HH:mm:ss");
                    lsEntryDate =  dModified.format(formatter);
                }
            } 
          }
          MiscUtil.close(loRS);
        } catch (SQLException e) {
          poJSON.put("result", "error");
          poJSON.put("message", e.getMessage());
          return poJSON;
        } 
        
        poJSON.put("result", "success");
        poJSON.put("sCompnyNm", lsEntry);
        poJSON.put("sEntryDte", lsEntryDate);
        return poJSON;
    }
    
    public String getSysUser(String fsId) throws SQLException, GuanzonException {
        String lsEntry = "";
        String lsSQL =   " SELECT b.sCompnyNm from xxxSysUser a " 
                       + " LEFT JOIN Client_Master b ON b.sClientID = a.sEmployNo ";
        lsSQL = MiscUtil.addCondition(lsSQL, " a.sUserIDxx =  " + SQLUtil.toSQL(fsId)) ;
        ResultSet loRS = poGRider.executeQuery(lsSQL);
        try {
          if (MiscUtil.RecordCount(loRS) > 0L) {
            if (loRS.next()) {
                lsEntry = loRS.getString("sCompnyNm");
            } 
          }
          MiscUtil.close(loRS);
        } catch (SQLException e) {
          poJSON.put("result", "error");
          poJSON.put("message", e.getMessage());
        } 
        return lsEntry;
    }

}
