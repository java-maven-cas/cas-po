package ph.com.guanzongroup.cas.po.controller;

import static ph.com.guanzongroup.cas.po.utility.Results.error;
import static ph.com.guanzongroup.cas.po.utility.Results.isSuccess;
import static ph.com.guanzongroup.cas.po.utility.Results.success;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import ph.com.guanzongroup.appdriver.agent.services.Model;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.appdriver.constant.Logical;
import ph.com.guanzongroup.cas.invx.whse.StockRequest;
import ph.com.guanzongroup.cas.invx.whse.services.InvWarehouseControllers;
import ph.com.guanzongroup.cas.invx.whse.status.StockRequestStatus;
import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;
import ph.com.guanzongroup.cas.po.model.Model_PO_Master;
import ph.com.guanzongroup.cas.poqt.services.QuotationControllers;
import ph.com.guanzongroup.cas.poqt.status.POQuotationStatus;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.ParseException;
import ph.com.guanzongroup.cas.poqt.controller.POQuotation;
import ph.com.guanzongroup.cas.poqt.controller.QuotationOrders;

/**
 * The documents a Purchase Order is created from: stock requests and PO
 * quotations.
 *
 * <ul>
 * <li>Picking sources: {@link #getAvailableSources()},
 * {@link #addStockRequestLines(String)}, {@link #addQuotationLines(String)}.</li>
 * <li>Status changes: {@link #prepare(String, List)} before the DB
 * transaction, {@link #save()} and {@link #updateQuotationStatus(String)}
 * inside it.</li>
 * </ul>
 *
 * Works with any {@link PurchaseOrder} controller.
 *
 * <p>
 * QUOTATION LINK: PO quotations belong to cas-poqt (POQuotation,
 * QuotationControllers, POQuotationStatus, QuotationOrders). This class,
 * PurchaseOrderValidator.validateQuotationLines and
 * Model_PO_Detail.POQuotationMaster() / POQuotationDetail() are the only
 * places cas-po uses them.</p>
 *
 * <p>
 * WI-0023 slice 4 (supplier quotation rules, section 7): a Selected quotation
 * may feed several POs until everything awarded is ordered; only its awarded
 * lines are offered, with what is left to order; it is posted when fully
 * ordered and goes back to Selected when it no longer is.</p>
 */
public class PurchaseOrderSourceDocuments {

    private static final Logger LOG = Logger.getLogger(PurchaseOrderSourceDocuments.class.getName());

    /** Adds an empty detail row to the purchase order (the controller's AddDetail). */
    @FunctionalInterface
    public interface RowAdder {

        JSONObject addRow() throws CloneNotSupportedException;
    }

    private final PurchaseOrder poPO;
    private final GRiderCAS poGRider;
    private final Supplier<InvWarehouseControllers> poWarehouse;
    private final Supplier<QuotationControllers> poQuotations;
    private final RowAdder poRowAdder;

    /** Stock requests whose ordered quantity changes with this PO. */
    private List<StockRequest> paStockRequests = new ArrayList<>();
    /** Quotations on this PO's current and removed lines; their status follows what is ordered. */
    private List<POQuotation> paQuotations = new ArrayList<>();

    public PurchaseOrderSourceDocuments(PurchaseOrder foPO, GRiderCAS foGRider,
            Supplier<InvWarehouseControllers> foWarehouse, Supplier<QuotationControllers> foQuotations,
            RowAdder foRowAdder) {
        poPO = foPO;
        poGRider = foGRider;
        poWarehouse = foWarehouse;
        poQuotations = foQuotations;
        poRowAdder = foRowAdder;
    }

    public void reset() {
        paStockRequests = new ArrayList<>();
        paQuotations = new ArrayList<>();
    }

    // =====================================================================
    // Status changes
    // =====================================================================
    /**
     * Before a status change or saving a confirmed PO: checks every source line
     * (validator) and loads the stock requests / quotations to update.
     *
     * @param faRemoved detail rows removed from the PO
     */
    public JSONObject prepare(String fsStatus, List<Model> faRemoved)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        reset();

        JSONObject loJSON = poPO.rules(fsStatus).validateSourceLines();
        if (!isSuccess(loJSON)) {
            return loJSON;
        }

        for (int lnCtr = 0; lnCtr < poPO.getDetailCount(); lnCtr++) {
            prepareLine(fsStatus, poPO.Detail(lnCtr), false);
        }
        if (faRemoved != null) {
            for (Model loRemoved : faRemoved) {
                prepareLine(fsStatus, (Model_PO_Detail) loRemoved, true);
            }
        }
        return success();
    }

    private void prepareLine(String fsStatus, Model_PO_Detail foDetail, boolean fbRemoved)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        String lsSourceNo = foDetail.getSouceNo();
        if (lsSourceNo == null || lsSourceNo.isEmpty()) {
            return;
        }
        if (PurchaseOrderStatus.SourceCode.STOCKREQUEST.equals(foDetail.getSouceCode())) {
            updateStockRequest(fsStatus, lsSourceNo, foDetail.getStockID(), foDetail.getQuantity().doubleValue(), fbRemoved);
        } else if (PurchaseOrderStatus.SourceCode.POQUOTATION.equals(foDetail.getSouceCode())) {
            addQuotation(lsSourceNo);
        }
    }

    /**
     * Loads the quotation once. Nothing is saved on the quotation itself: what
     * is ordered is read from the PO lines (QuotationOrders).
     */
    private void addQuotation(String fsQuotationNo)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        for (POQuotation loQuotation : paQuotations) {
            if (fsQuotationNo.equals(loQuotation.Master().getTransactionNo())) {
                return;
            }
        }
        paQuotations.add(openQuotation(fsQuotationNo));
    }

    private POQuotation openQuotation(String fsQuotationNo) throws SQLException, GuanzonException, CloneNotSupportedException {
        POQuotation loQuotation = poQuotations.get().POQuotation();
        loQuotation.InitTransaction();
        loQuotation.OpenTransaction(fsQuotationNo);
        return loQuotation;
    }

    /**
     * Sets the ordered quantity of one stock request item for the new status.
     *
     * <ul>
     * <li>CONFIRMED: what other POs ordered, plus this line (a line removed
     * from the PO no longer counts).</li>
     * <li>APPROVED: unchanged; the request is marked processed.</li>
     * <li>CANCELLED: what other POs ordered (this PO no longer counts).</li>
     * <li>VOID / RETURNED: the ordered total less this line.</li>
     * </ul>
     */
    private void updateStockRequest(String fsStatus, String fsRequestNo, String fsStockId, double fnQuantity,
            boolean fbRemoved)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        StockRequest loRequest = null;
        for (StockRequest loLoaded : paStockRequests) {
            if (fsRequestNo.equals(loLoaded.Master().getTransactionNo())) {
                loRequest = loLoaded;
                break;
            }
        }
        if (loRequest == null) {
            loRequest = poWarehouse.get().StockRequest();
            loRequest.InitTransaction();
            loRequest.OpenTransaction(fsRequestNo);
            loRequest.UpdateTransaction();
            paStockRequests.add(loRequest);
        }

        for (int lnRow = 0; lnRow < loRequest.getDetailCount(); lnRow++) {
            if (!fsStockId.equals(loRequest.Detail(lnRow).getStockId())) {
                continue;
            }

            double lnOrdered;
            switch (fsStatus) {
                case PurchaseOrderStatus.CONFIRMED:
                    lnOrdered = getOrderedQuantity(fsRequestNo, fsStockId, loRequest.getSourceCode(), true)
                            + (fbRemoved ? 0 : fnQuantity);
                    break;
                case PurchaseOrderStatus.APPROVED:
                    lnOrdered = loRequest.Detail(lnRow).getPurchase();
                    loRequest.Master().setProcessed(true);
                    loRequest.Master().setModifiedDate(poGRider.getServerDate());
                    loRequest.Master().setModifyingId(poGRider.getUserID());
                    break;
                case PurchaseOrderStatus.CANCELLED:
                    //only this PO's quantity is released; other POs' orders stay
                    lnOrdered = getOrderedQuantity(fsRequestNo, fsStockId, loRequest.getSourceCode(), true);
                    break;
                case PurchaseOrderStatus.VOID:
                case PurchaseOrderStatus.RETURNED:
                    lnOrdered = getOrderedQuantity(fsRequestNo, fsStockId, loRequest.getSourceCode(), false) - fnQuantity;
                    break;
                default:
                    lnOrdered = 0;
            }
            loRequest.Detail(lnRow).setPurchase(Math.max(lnOrdered, 0));
            loRequest.Detail(lnRow).setModifiedDate(poGRider.getServerDate());
            break;
        }
    }

    /** Quantity ordered by confirmed/approved POs (excluding this PO when fbExcludeThis). */
    private double getOrderedQuantity(String fsSourceNo, String fsStockId, String fsSourceCode, boolean fbExcludeThis)
            throws SQLException {
        String lsSQL = PurchaseOrderQueries.orderedQuantity(fsSourceNo, fsStockId, fsSourceCode,
                fbExcludeThis ? poPO.Master().getTransactionNo() : null);
        LOG.log(Level.FINE, lsSQL);
        ResultSet loRS = poGRider.executeQuery(lsSQL);
        if (loRS == null) {
            return 0;
        }
        try {
            return loRS.next() ? loRS.getDouble("nQuantity") : 0;
        } finally {
            MiscUtil.close(loRS);
        }
    }

    /** Saves the prepared stock requests (inside the PO's DB transaction). */
    public JSONObject save() throws SQLException, GuanzonException, CloneNotSupportedException {
        for (StockRequest loRequest : paStockRequests) {
            loRequest.Master().setModifyingId(poGRider.Encrypt(poGRider.getUserID()));
            loRequest.Master().setModifiedDate(poGRider.getServerDate());
            loRequest.setWithParent(true);
            JSONObject loJSON = loRequest.SaveTransaction();
            if ("error".equals((String) loJSON.get("result"))) {
                LOG.log(Level.WARNING, "Stock request saving failed: {0}", loJSON.get("message"));
                return loJSON;
            }
        }
        return success();
    }

    /**
     * WI-0023 (SQ-BR-027): each quotation on this PO's current or removed
     * lines follows what is ordered from it (inside the PO's DB transaction):
     * <ul>
     * <li>everything awarded is ordered and it is Selected (2): it is posted
     * (5);</li>
     * <li>no longer fully ordered and it is Posted (5): back to Selected
     * (2).</li>
     * </ul>
     * Ordered = the other POs that are not cancelled or void, plus this PO's
     * lines unless its new status is CANCELLED or VOID. A RETURNED PO still
     * counts (it is not cancelled or void).
     */
    public JSONObject updateQuotationStatus(String fsStatus)
            throws SQLException, GuanzonException, CloneNotSupportedException, ParseException {
        boolean lbCounts = !PurchaseOrderStatus.CANCELLED.equals(fsStatus) && !PurchaseOrderStatus.VOID.equals(fsStatus);
        for (POQuotation loQuotation : paQuotations) {
            String lsQuotationNo = loQuotation.Master().getTransactionNo();
            QuotationOrders loOrders = loadOrders(lsQuotationNo);
            if (lbCounts) {
                addThisOrder(loOrders, lsQuotationNo);
            }

            String lsQuotationStatus = loQuotation.Master().getTransactionStatus();
            JSONObject loJSON = null;
            if (loOrders.isFullyOrdered() && POQuotationStatus.APPROVED.equals(lsQuotationStatus)) {
                loQuotation.setWithParent(true);
                loJSON = loQuotation.PostTransaction("Fully ordered.");
            } else if (!loOrders.isFullyOrdered() && POQuotationStatus.POSTED.equals(lsQuotationStatus)) {
                //Proposed (O4): reopened as the request reopens; Approve is the 5 to 2 change
                loQuotation.setWithParent(true);
                loJSON = loQuotation.ApproveTransaction("No longer fully ordered.");
            }
            if (loJSON != null && "error".equals((String) loJSON.get("result"))) {
                LOG.log(Level.WARNING, "PO quotation {0} status not updated: {1}",
                        new Object[]{lsQuotationNo, loJSON.get("message")});
                return loJSON;
            }
        }
        return success();
    }

    /** What the other POs ordered from a quotation (this PO is added from memory). */
    protected QuotationOrders loadOrders(String fsQuotationNo) throws SQLException {
        return QuotationOrders.load(poGRider, fsQuotationNo, poPO.Master().getTransactionNo());
    }

    /** Adds this PO's lines of the quotation to what is ordered. */
    private void addThisOrder(QuotationOrders foOrders, String fsQuotationNo) {
        for (int lnRow = 0; lnRow < poPO.getDetailCount(); lnRow++) {
            Model_PO_Detail loLine = poPO.Detail(lnRow);
            if (PurchaseOrderStatus.SourceCode.POQUOTATION.equals(loLine.getSouceCode())
                    && fsQuotationNo.equals(loLine.getSouceNo()) && loLine.getStockID() != null) {
                foOrders.add(loLine.getStockID(), loLine.getQuantity() == null ? 0 : loLine.getQuantity().doubleValue());
            }
        }
    }

    // =====================================================================
    // Picking sources
    // =====================================================================
    /**
     * Stock requests and approved quotations that can still be ordered for the
     * PO's industry, company, supplier and category.
     *
     * @return "data": rows with sTransNox, sBranchCd, dTransact, sReferNox,
     * cTranStat, sBranchNm, total_details, request_type
     */
    public JSONObject getAvailableSources() throws SQLException {
        Model_PO_Master loMaster = poPO.Master();

        String lsStockRequests = MiscUtil.addCondition(PurchaseOrderQueries.stockRequestSources(), String.join(" AND ",
                "a.sIndstCdx = " + SQLUtil.toSQL(loMaster.getIndustryID()),
                "e.sCompnyID = " + SQLUtil.toSQL(loMaster.getCompanyID()),
                "(g.sSupplier = " + SQLUtil.toSQL(loMaster.getSupplierID()) + " OR g.sSupplier IS NULL)",
                "b.nApproved > 0",
                "a.cProcessd = " + SQLUtil.toSQL(Logical.NO),
                "b.nApproved <> (b.nIssueQty + b.nOrderQty)",
                "c.sCategCd1 = " + SQLUtil.toSQL(loMaster.getCategoryCode()),
                "a.cTranStat = " + SQLUtil.toSQL(StockRequestStatus.CONFIRMED)));
        //branches other than main office / warehouse see their own requests only
        if (!poGRider.isMainOffice() && !poGRider.isWarehouse()) {
            lsStockRequests += " AND a.sBranchCd = " + SQLUtil.toSQL(poGRider.getBranchCode());
        }
        lsStockRequests += " GROUP BY a.sTransNox"
                + " HAVING SUM(b.nApproved - (b.nIssueQty + b.nOrderQty)) > 0";

        //quotations are not filtered by branch (as requested by purchasing)
        //WI-0023 (SQ-BR-026): Selected, not expired, with an awarded line still to order
        String lsQuotations = PurchaseOrderQueries.quotationSources()
                + " WHERE " + String.join(" AND ",
                        "a.sIndstCdx = " + SQLUtil.toSQL(loMaster.getIndustryID()),
                        "a.sCompnyID = " + SQLUtil.toSQL(loMaster.getCompanyID()),
                        "a.sSupplier = " + SQLUtil.toSQL(loMaster.getSupplierID()),
                        "a.sCategrCd = " + SQLUtil.toSQL(loMaster.getCategoryCode()),
                        "a.cTranStat = " + SQLUtil.toSQL(POQuotationStatus.APPROVED),
                        "a.dValidity >= " + SQLUtil.toSQL(today()),
                        QuotationOrders.hasRemainingCondition("a", "b"))
                + " GROUP BY a.sTransNox";

        String lsSQL = lsStockRequests + " UNION " + lsQuotations + " ORDER BY dTransact, sBranchNm, sTransNox ASC";
        LOG.log(Level.FINE, lsSQL);

        ResultSet loRS = poGRider.executeQuery(lsSQL);
        if (loRS == null) {
            return error("Query execution failed.");
        }

        JSONArray laData = new JSONArray();
        try {
            while (loRS.next()) {
                JSONObject loRow = new JSONObject();
                loRow.put("sTransNox", loRS.getString("sTransNox"));
                loRow.put("sBranchCd", loRS.getString("sBranchCd"));
                loRow.put("dTransact", loRS.getDate("dTransact"));
                loRow.put("sReferNox", loRS.getString("sReferNox"));
                loRow.put("cTranStat", loRS.getString("cTranStat"));
                loRow.put("sBranchNm", loRS.getString("sBranchNm"));
                loRow.put("total_details", loRS.getInt("total_details"));
                loRow.put("request_type", loRS.getString("request_type"));
                laData.add(loRow);
            }
        } finally {
            MiscUtil.close(loRS);
        }

        JSONObject loJSON = success("Record loaded successfully.");
        loJSON.put("data", laData);
        return loJSON;
    }

    /** Adds the open items of a confirmed stock request as PO lines (quantity 0). */
    public JSONObject addStockRequestLines(String fsRequestNo)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        StockRequest loRequest = poWarehouse.get().StockRequest();
        if (!isSuccess(loRequest.InitTransaction()) || !isSuccess(loRequest.OpenTransaction(fsRequestNo))) {
            return error("No records found.");
        }

        if (allLinesAdded(loRequest)) {
            return error("All stock request details are already in purchase order detail.");
        }

        Set<String> loMatching = getMatchingStockRequestItems();
        if (loMatching == null) {
            return error("Query execution failed.");
        }
        boolean lbAllProcessed = true;

        for (int lnCtr = 0; lnCtr < loRequest.getDetailCount(); lnCtr++) {
            String lsStockId = loRequest.Detail(lnCtr).getStockId();
            if (!loMatching.contains(lsStockId)) {
                continue;
            }

            double lnApproved = loRequest.Detail(lnCtr).getApproved();
            double lnServed = loRequest.Detail(lnCtr).getIssued() + loRequest.Detail(lnCtr).getPurchase();
            if (lnApproved != lnServed) {
                lbAllProcessed = false;
            }

            if (hasLine(loRequest.Detail(lnCtr).getTransactionNo(), lsStockId) || lnApproved - lnServed <= 0) {
                continue;
            }

            //adds a row when the last row is used; otherwise the empty last row is filled
            poRowAdder.addRow();
            Model_PO_Detail loLine = poPO.Detail(poPO.getDetailCount() - 1);
            loLine.setSouceNo(loRequest.Detail(lnCtr).getTransactionNo());
            loLine.setTransactionNo(loRequest.Detail(lnCtr).getTransactionNo());
            loLine.setEntryNo(loRequest.Detail(lnCtr).getEntryNumber());
            loLine.setStockID(lsStockId);
            loLine.setRecordOrder(0);
            loLine.setUnitPrice(loRequest.Detail(lnCtr).Inventory().getCost().doubleValue());
            loLine.setQuantity(0);
            //stock-request lines are marked InvR so status changes update the request
            loLine.setSouceCode(PurchaseOrderStatus.SourceCode.STOCKREQUEST);
        }

        if (lbAllProcessed) {
            return error("All records are already processed!");
        }
        return success("Record loaded successfully.");
    }

    /** Items of confirmed stock requests matching the PO; null when the query fails. */
    private Set<String> getMatchingStockRequestItems() throws SQLException {
        Model_PO_Master loMaster = poPO.Master();
        String lsSQL = MiscUtil.addCondition(PurchaseOrderQueries.stockRequestItems(), String.join(" AND ",
                "a.sIndstCdx LIKE " + SQLUtil.toSQL("%" + loMaster.getIndustryID()),
                "e.sCompnyID LIKE " + SQLUtil.toSQL("%" + loMaster.getCompanyID()),
                "h.sCategrCd LIKE " + SQLUtil.toSQL("%" + loMaster.getCategoryCode()),
                "g.sSupplier LIKE " + SQLUtil.toSQL("%" + loMaster.getSupplierID()),
                "b.nApproved > 0",
                "a.cTranStat = " + SQLUtil.toSQL(Logical.YES)));
        LOG.log(Level.FINE, lsSQL);

        Set<String> loIds = new HashSet<>();
        ResultSet loRS = poGRider.executeQuery(lsSQL);
        if (loRS == null) {
            return null;
        }
        try {
            while (loRS.next()) {
                loIds.add(loRS.getString("sStockIDx"));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return loIds;
    }

    private boolean allLinesAdded(StockRequest foRequest) {
        for (int lnCtr = 0; lnCtr < foRequest.getDetailCount(); lnCtr++) {
            if (!hasLine(foRequest.Detail(lnCtr).getTransactionNo(), foRequest.Detail(lnCtr).getStockId())) {
                return false;
            }
        }
        return true;
    }

    /** Whether the PO already has a line for this source document item. */
    private boolean hasLine(String fsSourceNo, String fsStockId) {
        for (int lnRow = 0; lnRow < poPO.getDetailCount(); lnRow++) {
            if (Objects.equals(poPO.Detail(lnRow).getSouceNo(), fsSourceNo)
                    && Objects.equals(poPO.Detail(lnRow).getStockID(), fsStockId)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Adds the lines of a Selected PO quotation. Unit prices are net of the
     * line discounts, with the quotation's VAT and header discounts spread
     * evenly across the lines.
     *
     * <p>
     * NOTE: kept exactly as before (double arithmetic, even split per line,
     * per unit of the quoted quantity). Whether header discounts and VAT
     * should be split by line value instead is a question for accounting;
     * change it here once decided. The split still counts every quotation
     * line, including the lines the award removed, so a removed line's share
     * is not moved to the awarded ones.</p>
     *
     * <p>
     * WI-0023 slice 4 (SQ-BR-025, SQ-BR-026): only a Selected, unexpired
     * quotation; only its awarded lines; each line orders what is left after
     * the other POs (not cancelled or void). A quotation may now feed several
     * POs.</p>
     */
    public JSONObject addQuotationLines(String fsQuotationNo)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        POQuotation loQuotation = poQuotations.get().POQuotation();
        if (!isSuccess(loQuotation.InitTransaction()) || !isSuccess(loQuotation.OpenTransaction(fsQuotationNo))) {
            return error("No records found.");
        }

        if (!POQuotationStatus.APPROVED.equals(loQuotation.Master().getTransactionStatus())) {
            return error("Quotation " + fsQuotationNo + " is not selected, or everything awarded on it is already ordered.");
        }
        if (isExpired(loQuotation.Master().getValidityDate())) {
            return error("Quotation " + fsQuotationNo + " has expired and can no longer be ordered.");
        }

        if (allLinesAdded(loQuotation)) {
            return error("All PO Quotation details are already in purchase order detail.");
        }

        QuotationOrders loOrders = loadOrders(fsQuotationNo);
        boolean lbAdded = false;

        int lnLines = loQuotation.getDetailCount();
        double ldblVATAmount = 0.0000;
        double ldblDiscountAmt = 0.0000;
        double ldblDiscountRateAmt = 0.0000;
        double ldblRemainingDiscount = 0.0000;
        if (loQuotation.Master().getVatAmount() > 0.0000) {
            ldblVATAmount = loQuotation.Master().getVatAmount() / lnLines;
        }
        if (loQuotation.Master().getAdditionalDiscountAmount() > 0.0000) {
            ldblDiscountAmt = loQuotation.Master().getAdditionalDiscountAmount() / lnLines;
        }
        if (loQuotation.Master().getDiscountRate() > 0) {
            ldblDiscountRateAmt = loQuotation.Master().getGrossAmount() * (loQuotation.Master().getDiscountRate() / 100) / lnLines;
        }

        for (int lnCtr = 0; lnCtr < lnLines; lnCtr++) {
            String lsStockId = quotedStockId(loQuotation, lnCtr);
            double ldblMasterDiscount;
            double ldblUnitPrice;

            double lnRemaining = remaining(loOrders, loQuotation.Detail(lnCtr).getEntryNo());
            if (lnRemaining > 0 && lsStockId != null && !lsStockId.isEmpty()
                    && !hasLine(loQuotation.Detail(lnCtr).getTransactionNo(), lsStockId)) {
                double lnQuantity = loQuotation.Detail(lnCtr).getQuantity();
                int lnLastIndex = poPO.getDetailCount() - 1;
                Model_PO_Detail loLine = poPO.Detail(lnLastIndex);
                loLine.setSouceNo(loQuotation.Detail(lnCtr).getTransactionNo());
                loLine.setTransactionNo(loQuotation.Detail(lnCtr).getTransactionNo());
                loLine.setRecordOrder(loQuotation.Detail(lnCtr).getQuantity());
                loLine.setUnitPrice(loQuotation.Detail(lnCtr).getUnitPrice());
                loLine.setQuantity(lnRemaining); //what is left to order (the price stays per unit)
                lbAdded = true;
                loLine.setSouceCode(loQuotation.getSourceCode());
                loLine.setStockID(lsStockId);

                //line discount
                double ldblDetailDiscountRate = 0.0000;
                if (loQuotation.Detail(lnCtr).getDiscountRate() > 0.00) {
                    ldblDetailDiscountRate = loQuotation.Detail(lnCtr).getUnitPrice() * (loQuotation.Detail(lnCtr).getDiscountRate() / 100);
                }
                ldblUnitPrice = loQuotation.Detail(lnCtr).getUnitPrice() - (ldblDetailDiscountRate + loQuotation.Detail(lnCtr).getDiscountAmount());
                if (loQuotation.Master().isVatable()) {
                    ldblUnitPrice = ldblUnitPrice + (ldblVATAmount / lnQuantity);
                }

                //header discount per unit; what does not fit carries over to the next line
                ldblMasterDiscount = (ldblDiscountAmt + ldblDiscountRateAmt + ldblRemainingDiscount) / lnQuantity;
                if (ldblMasterDiscount > ldblUnitPrice) {
                    ldblRemainingDiscount = (ldblDiscountAmt + ldblDiscountRateAmt + ldblRemainingDiscount) - (ldblUnitPrice * lnQuantity);
                    ldblUnitPrice = 0.0000;
                } else {
                    ldblRemainingDiscount = 0.0000;
                    ldblUnitPrice = ldblUnitPrice - ldblMasterDiscount;
                }

                loLine.setUnitPrice(ldblUnitPrice);
                poRowAdder.addRow();
            }

            //after the last line: spread any discount left over the lines that still have a price
            if (lnCtr == lnLines - 1 && ldblRemainingDiscount > 0.0000) {
                for (int lnRow = 0; lnRow < poPO.getDetailCount(); lnRow++) {
                    Model_PO_Detail loLine = poPO.Detail(lnRow);
                    if (Objects.equals(loLine.getSouceNo(), loQuotation.Master().getTransactionNo())
                            && Objects.equals(loLine.getSouceCode(), loQuotation.getSourceCode())
                            && loLine.getUnitPrice().doubleValue() > 0.0000) {
                        ldblUnitPrice = loLine.getUnitPrice().doubleValue();
                        ldblMasterDiscount = ldblRemainingDiscount / loLine.getRecordOrder().doubleValue();
                        if (ldblMasterDiscount > ldblUnitPrice) {
                            ldblRemainingDiscount = ldblRemainingDiscount - (ldblUnitPrice * loLine.getRecordOrder().doubleValue());
                            ldblUnitPrice = 0.0000;
                        } else {
                            ldblRemainingDiscount = 0.0000;
                            ldblUnitPrice = ldblUnitPrice - ldblMasterDiscount;
                        }
                        loLine.setUnitPrice(ldblUnitPrice);
                        if (ldblRemainingDiscount <= 0.0000) {
                            break;
                        }
                    }
                }
            }
        }

        if (!lbAdded) {
            return error("Everything awarded on quotation " + fsQuotationNo + " is already ordered.");
        }
        return success("Record loaded successfully.");
    }

    /** What is left to order of one awarded line; 0 for a line the award removed. */
    private static double remaining(QuotationOrders foOrders, int fnEntryNo) {
        for (QuotationOrders.Line loLine : foOrders.getLines()) {
            if (loLine.getEntryNo() == fnEntryNo) {
                return loLine.getRemaining();
            }
        }
        return 0;
    }

    /** The quoted item, or its replacement when the supplier offered one. */
    private static String quotedStockId(POQuotation foQuotation, int fnRow) {
        String lsReplace = foQuotation.Detail(fnRow).getReplaceId();
        return lsReplace != null && !lsReplace.isEmpty() ? lsReplace : foQuotation.Detail(fnRow).getStockId();
    }

    /** Whether every awarded (included) line is already on the PO. */
    private boolean allLinesAdded(POQuotation foQuotation) {
        for (int lnCtr = 0; lnCtr < foQuotation.getDetailCount(); lnCtr++) {
            if (foQuotation.Detail(lnCtr).isReverse() && !hasLine(foQuotation.Detail(lnCtr).getTransactionNo(), quotedStockId(foQuotation, lnCtr))) {
                return false;
            }
        }
        return true;
    }

    // =====================================================================
    // Helpers
    // =====================================================================
    /** The server date as yyyy-MM-dd. */
    private String today() throws SQLException {
        return new SimpleDateFormat("yyyy-MM-dd").format(poGRider.getServerDate());
    }

    /** SQ-BR-025: the validity date is before the server date. */
    private boolean isExpired(java.util.Date fdValidity) throws SQLException {
        return fdValidity == null || new SimpleDateFormat("yyyy-MM-dd").format(fdValidity).compareTo(today()) < 0;
    }

}
