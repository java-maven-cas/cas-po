package ph.com.guanzongroup.cas.po.controller;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;
import ph.com.guanzongroup.cas.po.utility.Results;

/**
 * WI-0024 (PO Cancellation rules, sections 5 to 7): the PO side of a PO
 * cancellation, run inside the cancellation's DB transaction.
 * <ul>
 * <li>Confirm adds each line's quantity to {@code PO_Detail.nCancelld}
 * (it used to overwrite it, F1).</li>
 * <li>Cancelling a confirmed cancellation deducts it again (it never did, F3;
 * voiding an open one set it negative, F2).</li>
 * <li>A PO is closed (Cancelled) only when every line is fully cancelled and
 * nothing was received (F4); the reversal puts back only a PO that this
 * cancellation closed (F5).</li>
 * </ul>
 * The PO line is read and changed with one SQL update each, so a line
 * cancelled by another cancellation in the meantime is counted.
 */
public class POCancellationBalance {

    private static final double EPSILON = 0.00001;
    private static final String PO_TABLE = "PO_Master";

    /** One cancellation line: the PO, the item and the quantity cancelled. */
    public static final class Line {

        final String orderNo;
        final String stockId;
        final double quantity;

        public Line(String fsOrderNo, String fsStockId, double fnQuantity) {
            orderNo = fsOrderNo == null ? "" : fsOrderNo.trim();
            stockId = fsStockId == null ? "" : fsStockId.trim();
            quantity = fnQuantity;
        }

        boolean isEmpty() {
            return orderNo.isEmpty() || stockId.isEmpty() || quantity <= 0;
        }
    }

    private final GRiderCAS poGRider;
    private final String psBranchCd;

    public POCancellationBalance(GRiderCAS foGRider, String fsBranchCd) {
        poGRider = foGRider;
        psBranchCd = fsBranchCd == null ? "" : fsBranchCd;
    }

    /** Rules section 4 (decision 2): the PO statuses a cancellation may come from. */
    public static final String[] ELIGIBLE_PO_STATUS = {
        PurchaseOrderStatus.APPROVED, PurchaseOrderStatus.POSTED, PurchaseOrderStatus.PAID};

    /** Approved, Posted or Paid; Processed (2) is not eligible. */
    public static boolean isEligible(String fsPOStatus) {
        for (String lsStatus : ELIGIBLE_PO_STATUS) {
            if (lsStatus.equals(fsPOStatus)) {
                return true;
            }
        }
        return false;
    }

    /** The SQL condition for an eligible PO, on the given status column. */
    public static String eligibleCondition(String fsColumn) {
        StringBuilder loSQL = new StringBuilder(fsColumn).append(" IN (");
        for (int lnCtr = 0; lnCtr < ELIGIBLE_PO_STATUS.length; lnCtr++) {
            loSQL.append(lnCtr == 0 ? "" : ", ").append(SQLUtil.toSQL(ELIGIBLE_PO_STATUS[lnCtr]));
        }
        return loSQL.append(")").toString();
    }

    /**
     * Rules section 4, O5 (owner 2026-12-22: "own branch only"): the PO lookup
     * shows only POs of the user's branch.
     */
    public static String ownBranchCondition(String fsColumn, String fsBranchCd) {
        return fsColumn + " = " + SQLUtil.toSQL(fsBranchCd);
    }

    /** Rules section 4 (PC-BR-002): ordered less received and cancelled; never negative. */
    public static double outstanding(Object foOrdered, Object foReceived, Object foCancelled) {
        return Math.max(0, number(foOrdered) - (number(foReceived) + number(foCancelled)));
    }

    private static double number(Object foValue) {
        return foValue == null ? 0 : Double.parseDouble(String.valueOf(foValue));
    }

    /** The name of a PO status code, for messages. */
    static String statusName(String fsPOStatus) {
        switch (fsPOStatus == null ? "" : fsPOStatus) {
            case PurchaseOrderStatus.OPEN: return "Open";
            case PurchaseOrderStatus.CONFIRMED: return "Confirmed";
            case PurchaseOrderStatus.PROCESSED: return "Processed";
            case PurchaseOrderStatus.CANCELLED: return "Cancelled";
            case PurchaseOrderStatus.VOID: return "Void";
            case PurchaseOrderStatus.APPROVED: return "Approved";
            case PurchaseOrderStatus.POSTED: return "Posted";
            case PurchaseOrderStatus.PAID: return "Paid";
            case PurchaseOrderStatus.RETURNED: return "Returned";
            default: return fsPOStatus;
        }
    }

    /** The PO's status now; null when the PO is not found. */
    public String orderStatus(String fsOrderNo) throws SQLException {
        ResultSet loRS = query("SELECT cTranStat FROM PO_Master WHERE sTransNox = " + SQLUtil.toSQL(fsOrderNo),
                "Unable to load PO " + fsOrderNo + ".");
        try {
            return loRS.next() ? loRS.getString("cTranStat") : null;
        } finally {
            MiscUtil.close(loRS);
        }
    }

    /** The remarks written on a PO that a cancellation closed (section 6). */
    public static String closingRemarks(String fsCancellationNo) {
        return "Fully cancelled by PO cancellation " + fsCancellationNo + ".";
    }

    /** The POs of the lines, in order, once each. */
    public static List<String> orderNos(List<Line> faLines) {
        Set<String> laOrders = new LinkedHashSet<>();
        for (Line loLine : faLines) {
            if (!loLine.isEmpty()) {
                laOrders.add(loLine.orderNo);
            }
        }
        return new ArrayList<>(laOrders);
    }

    /**
     * Confirm (section 5): adds each line's quantity to the PO line, refused
     * when it is more than what is still outstanding at this moment.
     */
    public JSONObject add(List<Line> faLines) throws SQLException, GuanzonException {
        for (Line loLine : faLines) {
            if (loLine.isEmpty()) {
                continue;
            }
            POLine loTarget = null;
            double lnOutstanding = 0;
            String lsItem = loLine.stockId;
            for (POLine loRow : load(loLine)) {
                lsItem = loRow.item;
                double lnLeft = loRow.quantity - (loRow.received + loRow.cancelled);
                if (lnLeft + EPSILON >= loLine.quantity) {
                    loTarget = loRow;
                    break;
                }
                lnOutstanding = Math.max(lnOutstanding, lnLeft);
            }
            if (loTarget == null) {
                return Results.error("The quantity of " + lsItem + " to cancel (" + plain(loLine.quantity)
                        + ") is more than what is still outstanding on PO " + loLine.orderNo
                        + " (" + plain(Math.max(lnOutstanding, 0)) + ").");
            }
            JSONObject loJSON = update(loTarget, loLine.quantity);
            if (!Results.isSuccess(loJSON)) {
                return loJSON;
            }
        }
        return Results.success();
    }

    /**
     * Cancel (section 7): gives each line's quantity back to the PO line,
     * refused when the line no longer has that much cancelled.
     */
    public JSONObject deduct(List<Line> faLines) throws SQLException, GuanzonException {
        for (Line loLine : faLines) {
            if (loLine.isEmpty()) {
                continue;
            }
            POLine loTarget = null;
            String lsItem = loLine.stockId;
            double lnCancelled = 0;
            POLine loReceived = null;
            for (POLine loRow : load(loLine)) {
                lsItem = loRow.item;
                lnCancelled = Math.max(lnCancelled, loRow.cancelled);
                if (loRow.cancelled + EPSILON < loLine.quantity) {
                    continue;
                }
                //decision 6: ordered >= received + what stays cancelled
                if (loRow.quantity + EPSILON >= loRow.received + (loRow.cancelled - loLine.quantity)) {
                    loTarget = loRow;
                    break;
                }
                loReceived = loRow;
            }
            if (loTarget == null && loReceived != null) {
                return Results.error("Unable to give back " + plain(loLine.quantity) + " of " + lsItem
                        + " to PO " + loLine.orderNo + ": it was received since (ordered " + plain(loReceived.quantity)
                        + ", received " + plain(loReceived.received) + ", cancelled " + plain(loReceived.cancelled) + ").");
            }
            if (loTarget == null) {
                return Results.error("Unable to give back " + plain(loLine.quantity) + " of " + lsItem
                        + " to PO " + loLine.orderNo + ": only " + plain(lnCancelled) + " is cancelled on it.");
            }
            JSONObject loJSON = update(loTarget, -loLine.quantity);
            if (!Results.isSuccess(loJSON)) {
                return loJSON;
            }
        }
        return Results.success();
    }

    /** Section 6: every line is fully cancelled and nothing was received. */
    public boolean isFullyCancelled(String fsOrderNo) throws SQLException {
        String lsSQL = "SELECT COUNT(*) nLines,"
                + " SUM(IF(nCancelld + " + EPSILON + " >= nQuantity AND nReceived = 0, 1, 0)) nClosed"
                + " FROM PO_Detail"
                + " WHERE sTransNox = " + SQLUtil.toSQL(fsOrderNo);
        ResultSet loRS = query(lsSQL, "Unable to check the lines of PO " + fsOrderNo + ".");
        try {
            if (!loRS.next()) {
                return false;
            }
            int lnLines = loRS.getInt("nLines");
            return lnLines > 0 && lnLines == loRS.getInt("nClosed");
        } finally {
            MiscUtil.close(loRS);
        }
    }

    /**
     * Section 7: the PO is Cancelled and its latest Cancelled history row is
     * the one this cancellation wrote (its remarks), so the reversal may put
     * it back.
     */
    public boolean wasClosedBy(String fsOrderNo, String fsCancellationNo) throws SQLException {
        String lsSQL = "SELECT a.cTranStat,"
                + " (SELECT h.sRemarksx FROM Transaction_Status_History h"
                + " WHERE h.sTableNme = " + SQLUtil.toSQL(PO_TABLE)
                + " AND h.sSourceNo = a.sTransNox"
                + " AND h.cRefrStat = " + SQLUtil.toSQL(PurchaseOrderStatus.CANCELLED)
                + " ORDER BY h.dModified DESC, h.sTransNox DESC LIMIT 1) xRemarks"
                + " FROM PO_Master a"
                + " WHERE a.sTransNox = " + SQLUtil.toSQL(fsOrderNo);
        ResultSet loRS = query(lsSQL, "Unable to check the status of PO " + fsOrderNo + ".");
        try {
            return loRS.next()
                    && PurchaseOrderStatus.CANCELLED.equals(loRS.getString("cTranStat"))
                    && closingRemarks(fsCancellationNo).equals(loRS.getString("xRemarks"));
        } finally {
            MiscUtil.close(loRS);
        }
    }

    /** A PO line as stored now. */
    static final class POLine {

        final String orderNo;
        final int entryNo;
        final String item;
        final double quantity;
        final double received;
        final double cancelled;

        POLine(String fsOrderNo, int fnEntryNo, String fsItem, double fnQuantity, double fnReceived, double fnCancelled) {
            orderNo = fsOrderNo;
            entryNo = fnEntryNo;
            item = fsItem;
            quantity = fnQuantity;
            received = fnReceived;
            cancelled = fnCancelled;
        }
    }

    /**
     * The PO's lines of the item, in entry order. NOTE: a cancellation line
     * names the PO and the item only (as found); when the item is on the PO
     * twice, the first line that fits is used.
     */
    List<POLine> load(Line foLine) throws SQLException {
        String lsSQL = "SELECT a.nEntryNox, a.nQuantity, a.nReceived, a.nCancelld,"
                + " IFNULL(b.sDescript, a.sStockIDx) xDescript"
                + " FROM PO_Detail a"
                + " LEFT JOIN Inventory b ON b.sStockIDx = a.sStockIDx"
                + " WHERE a.sTransNox = " + SQLUtil.toSQL(foLine.orderNo)
                + " AND a.sStockIDx = " + SQLUtil.toSQL(foLine.stockId)
                + " ORDER BY a.nEntryNox"
                + " FOR UPDATE";
        ResultSet loRS = query(lsSQL, "Unable to load the lines of PO " + foLine.orderNo + ".");
        List<POLine> laLines = new ArrayList<>();
        try {
            while (loRS.next()) {
                laLines.add(new POLine(foLine.orderNo, loRS.getInt("nEntryNox"), loRS.getString("xDescript"),
                        loRS.getDouble("nQuantity"), loRS.getDouble("nReceived"), loRS.getDouble("nCancelld")));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laLines;
    }

    private JSONObject update(POLine foLine, double fnChange) throws SQLException, GuanzonException {
        String lsSQL = "UPDATE PO_Detail SET"
                + " nCancelld = nCancelld + (" + fnChange + ")"
                + ", dModified = " + SQLUtil.toSQL(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(poGRider.getServerDate()))
                + " WHERE sTransNox = " + SQLUtil.toSQL(foLine.orderNo)
                + " AND nEntryNox = " + foLine.entryNo;
        if (poGRider.executeQuery(lsSQL, "PO_Detail", psBranchCd, "", "") <= 0) {
            return Results.error("Unable to update the cancelled quantity of " + foLine.item + " on PO " + foLine.orderNo + ".");
        }
        return Results.success();
    }

    private ResultSet query(String fsSQL, String fsError) throws SQLException {
        ResultSet loRS = poGRider.executeQuery(fsSQL);
        if (loRS == null) {
            throw new SQLException(fsError);
        }
        return loRS;
    }

    /** 2.0 shows as 2; 2.5 as 2.5. */
    static String plain(double fnValue) {
        return fnValue == Math.rint(fnValue) ? String.valueOf((long) fnValue) : String.valueOf(fnValue);
    }
}
