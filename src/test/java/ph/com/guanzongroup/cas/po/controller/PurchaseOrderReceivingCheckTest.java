package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import org.json.simple.JSONObject;
import org.junit.Test;

/**
 * Receive on PO History: suppliers deliver in batches, so a PO can be received
 * again while something is left; a fully received PO is not forwarded.
 */
public class PurchaseOrderReceivingCheckTest {

    /** PO lines: {stock, ordered, cancelled}; received per stock: {stock, qty}; earlier receivings. */
    private final List<Object[]> paLines = new ArrayList<>();
    private final List<Object[]> paReceived = new ArrayList<>();
    private final List<String> paReceivings = new ArrayList<>();
    private final List<String> paSQL = new ArrayList<>();

    private static ResultSet rows(List<Object[]> faRows, String... faColumns) throws SQLException {
        ResultSet loRS = mock(ResultSet.class);
        final int[] lnRow = {-1};
        when(loRS.next()).thenAnswer(inv -> ++lnRow[0] < faRows.size());
        for (int lnCol = 0; lnCol < faColumns.length; lnCol++) {
            final int lnIndex = lnCol;
            when(loRS.getString(faColumns[lnCol])).thenAnswer(inv -> String.valueOf(faRows.get(lnRow[0])[lnIndex]));
            when(loRS.getDouble(faColumns[lnCol])).thenAnswer(inv -> ((Number) faRows.get(lnRow[0])[lnIndex]).doubleValue());
        }
        return loRS;
    }

    private JSONObject check() throws SQLException {
        GRiderCAS loApp = mock(GRiderCAS.class);
        when(loApp.executeQuery(anyString())).thenAnswer(inv -> {
            String lsSQL = inv.getArgument(0);
            paSQL.add(lsSQL);
            if (lsSQL.startsWith("SELECT DISTINCT a.sTransNox")) {
                List<Object[]> laRows = new ArrayList<>();
                for (String lsNo : paReceivings) {
                    laRows.add(new Object[]{lsNo});
                }
                return rows(laRows, "sTransNox");
            }
            if (lsSQL.contains("FROM PO_Detail")) {
                return rows(paLines, "sStockIDx", "nQuantity", "nCancelld");
            }
            return rows(paReceived, "sStockIDx", "nReceived");
        });
        return new PurchaseOrderReceivingCheck(loApp).check("GCC626000001");
    }

    @Test
    public void aFirstDeliveryCanBeReceived() throws Exception {
        paLines.add(new Object[]{"S001", 10, 0});
        paLines.add(new Object[]{"S002", 5, 1});
        JSONObject loJSON = check();
        assertEquals("success", loJSON.get("result"));
        assertEquals(14.0, (Double) loJSON.get("remaining"), 0.0001);
        assertTrue(((List<?>) loJSON.get("receivings")).isEmpty());
        assertTrue("cancelled and void receivings do not count",
                paSQL.get(0).contains("a.cTranStat NOT IN ('3', '4')") && paSQL.get(0).contains("b.sOrderNox = 'GCC626000001'"));
    }

    @Test
    public void aPartlyDeliveredOrderCanTakeTheNextBatch() throws Exception {
        paLines.add(new Object[]{"S001", 10, 0});
        paLines.add(new Object[]{"S002", 5, 0});
        paReceived.add(new Object[]{"S001", 10});
        paReceived.add(new Object[]{"S002", 2});
        paReceivings.add("GCC626R00001");
        JSONObject loJSON = check();
        assertEquals("success", loJSON.get("result"));
        assertEquals(3.0, (Double) loJSON.get("remaining"), 0.0001);
        assertEquals("[GCC626R00001]", loJSON.get("receivings").toString());
    }

    @Test
    public void aFullyReceivedOrderIsRefused() throws Exception {
        paLines.add(new Object[]{"S001", 10, 0});
        paLines.add(new Object[]{"S002", 5, 2});
        paReceived.add(new Object[]{"S001", 10});
        paReceived.add(new Object[]{"S002", 3});
        paReceivings.addAll(Arrays.asList("GCC626R00001", "GCC626R00007"));
        JSONObject loJSON = check();
        assertEquals("error", loJSON.get("result"));
        assertEquals("Purchase order GCC626000001 already has purchase receiving encoded for all its items "
                + "(GCC626R00001, GCC626R00007).", loJSON.get("message"));
    }

    @Test
    public void remainingQuantitiesPerItemForTheReceivingScreen() throws Exception {
        paLines.add(new Object[]{"S001", 10, 0});
        paLines.add(new Object[]{"S002", 5, 0});
        paLines.add(new Object[]{"S003", 4, 4});
        paReceived.add(new Object[]{"S001", 6});
        paReceived.add(new Object[]{"S009", 1}); //not on the PO: ignored
        GRiderCAS loApp = mock(GRiderCAS.class);
        when(loApp.executeQuery(anyString())).thenAnswer(inv -> ((String) inv.getArgument(0)).contains("FROM PO_Detail")
                ? rows(paLines, "sStockIDx", "nQuantity", "nCancelld") : rows(paReceived, "sStockIDx", "nReceived"));
        Map<String, Double> laLeft = new PurchaseOrderReceivingCheck(loApp).remainingByStock("GCC626000001");
        assertEquals("{S001=4.0, S002=5.0}", laLeft.toString());
    }

    @Test
    public void aFailedCheckIsReported() throws Exception {
        GRiderCAS loApp = mock(GRiderCAS.class);
        when(loApp.executeQuery(anyString())).thenThrow(new SQLException("connection lost"));
        JSONObject loJSON = new PurchaseOrderReceivingCheck(loApp).check("GCC626000001");
        assertEquals("error", loJSON.get("result"));
        assertEquals("Unable to check the purchase receivings of GCC626000001: connection lost", loJSON.get("message"));
    }
}
