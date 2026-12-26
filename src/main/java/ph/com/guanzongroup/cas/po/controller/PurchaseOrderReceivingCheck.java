package ph.com.guanzongroup.cas.po.controller;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import org.json.simple.JSONObject;

/**
 * Before a purchase order is forwarded to Purchase Receiving: what is still
 * undelivered? Suppliers may deliver a PO in batches, so a PO can be received
 * again while some quantity is left.
 *
 * <p>
 * Left per item = ordered (PO_Detail.nQuantity) − cancelled (nCancelld) − the
 * quantity on its receivings (PO_Receiving_Detail.nQuantity with sOrderNox =
 * the PO, same sStockIDx). Every receiving counts, also one still open, so an
 * encoded batch is not encoded twice; cancelled ('3') and void ('4') receivings
 * do not count (status codes as cas-purchasing's PurchaseOrderReceivingStatus).
 * </p>
 */
public class PurchaseOrderReceivingCheck {

    /** The key the Purchase Receiving entry screen registers (ScreenEntry.of(..., SCREEN_KEY)). */
    public static final String SCREEN_KEY = "cas:po-receiving-entry";

    /**
     * The method that screen offers to start a receiving from a PO:
     * receivePurchaseOrder(String poTransNo); it should take the quantities of
     * {@link #remainingByStock(String)}.
     */
    public static final String RECEIVE_METHOD = "receivePurchaseOrder";

    private static final String CANCELLED = "3";
    private static final String VOID = "4";

    private final GRiderCAS poGRider;

    public PurchaseOrderReceivingCheck(GRiderCAS foGRider) {
        poGRider = foGRider;
    }

    /** The receivings (transaction numbers, not cancelled / void) that include the PO; empty when none. */
    public List<String> receivingsOf(String fsOrderNo) throws SQLException {
        List<String> laReceivings = new ArrayList<>();
        ResultSet loRS = poGRider.executeQuery("SELECT DISTINCT a.sTransNox"
                + " FROM PO_Receiving_Master a"
                + " LEFT JOIN PO_Receiving_Detail b ON b.sTransNox = a.sTransNox"
                + " WHERE b.sOrderNox = " + SQLUtil.toSQL(fsOrderNo)
                + " AND " + counted("a")
                + " ORDER BY a.sTransNox");
        try {
            while (loRS != null && loRS.next()) {
                laReceivings.add(loRS.getString("sTransNox"));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laReceivings;
    }

    /** Undelivered quantity per stock ID (only items with something left), in PO order. */
    public Map<String, Double> remainingByStock(String fsOrderNo) throws SQLException {
        Map<String, Double> laLeft = new LinkedHashMap<>();
        ResultSet loRS = poGRider.executeQuery("SELECT sStockIDx, SUM(nQuantity) nQuantity, SUM(nCancelld) nCancelld"
                + " FROM PO_Detail"
                + " WHERE sTransNox = " + SQLUtil.toSQL(fsOrderNo)
                + " GROUP BY sStockIDx"
                + " ORDER BY MIN(nEntryNox)");
        try {
            while (loRS != null && loRS.next()) {
                laLeft.put(loRS.getString("sStockIDx"), loRS.getDouble("nQuantity") - loRS.getDouble("nCancelld"));
            }
        } finally {
            MiscUtil.close(loRS);
        }

        loRS = poGRider.executeQuery("SELECT b.sStockIDx, SUM(b.nQuantity) nReceived"
                + " FROM PO_Receiving_Master a"
                + " LEFT JOIN PO_Receiving_Detail b ON b.sTransNox = a.sTransNox"
                + " WHERE b.sOrderNox = " + SQLUtil.toSQL(fsOrderNo)
                + " AND " + counted("a")
                + " GROUP BY b.sStockIDx");
        try {
            while (loRS != null && loRS.next()) {
                String lsStock = loRS.getString("sStockIDx");
                if (laLeft.containsKey(lsStock)) {
                    laLeft.put(lsStock, laLeft.get(lsStock) - loRS.getDouble("nReceived"));
                }
            }
        } finally {
            MiscUtil.close(loRS);
        }

        laLeft.values().removeIf(lnLeft -> lnLeft <= 0.00001);
        return laLeft;
    }

    /**
     * Success when something is still undelivered: "receivings" lists the
     * earlier batches (empty for a first delivery) and "remaining" the
     * undelivered quantity. Error when everything was already received.
     */
    @SuppressWarnings("unchecked")
    public JSONObject check(String fsOrderNo) {
        JSONObject loJSON = new JSONObject();
        try {
            List<String> laReceivings = receivingsOf(fsOrderNo);
            Map<String, Double> laLeft = remainingByStock(fsOrderNo);
            if (laLeft.isEmpty()) {
                loJSON.put("result", "error");
                if (laReceivings.isEmpty()) {
                    loJSON.put("message", "Purchase order " + fsOrderNo + " has nothing left to receive.");
                } else {
                    loJSON.put("message", "Purchase order " + fsOrderNo + " already has purchase receiving encoded for all its items ("
                            + String.join(", ", laReceivings) + ").");
                }
                return loJSON;
            }
            double lnLeft = 0;
            for (Double lnQty : laLeft.values()) {
                lnLeft += lnQty;
            }
            loJSON.put("result", "success");
            loJSON.put("receivings", laReceivings);
            loJSON.put("remaining", lnLeft);
        } catch (SQLException ex) {
            loJSON.put("result", "error");
            loJSON.put("message", "Unable to check the purchase receivings of " + fsOrderNo + ": " + ex.getMessage());
        }
        return loJSON;
    }

    /** Receivings that count: not cancelled, not void. */
    private static String counted(String fsAlias) {
        return fsAlias + ".cTranStat NOT IN (" + SQLUtil.toSQL(CANCELLED) + ", " + SQLUtil.toSQL(VOID) + ")";
    }
}
