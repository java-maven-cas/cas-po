package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * MC Variant / Color searches (owner 2026-12-08): the unit list and its
 * columns. The lookup dialog itself needs a screen (NOT_RUN here).
 */
public class PurchaseOrderUnitSearchTest {

    private static final String BROWSE = "SELECT a.sStockIDx FROM Inventory a WHERE a.cRecdStat IN ('1', '2', '3')";

    @Test
    public void listsTheBrandsUnitsOfTheLinesModelAndVariant() {
        String lsSQL = PurchaseOrderSearch.unitQuery(BROWSE, "SUP01", "BR01", "01", "0001", "MD01", "VR01");
        assertTrue(lsSQL.contains("g.sSupplier = 'SUP01'"));
        assertTrue(lsSQL.contains("a.sBrandIDx = 'BR01'"));
        assertTrue(lsSQL.contains("a.sIndstCdx = '01'"));
        assertTrue(lsSQL.contains("a.sCategCd1 = '0001'"));
        assertTrue(lsSQL.contains("a.sModelIDx = 'MD01'"));
        assertTrue(lsSQL.contains("a.sVrntIDxx = 'VR01'"));
        assertTrue(lsSQL.endsWith(" GROUP BY a.sStockIDx"));
    }

    @Test
    public void leavesOutWhatIsNotSet() {
        String lsSQL = PurchaseOrderSearch.unitQuery(BROWSE, null, "BR01", null, null, null, null);
        assertTrue(lsSQL.contains("a.sBrandIDx = 'BR01'"));
        assertFalse(lsSQL.contains("sSupplier"));
        assertFalse(lsSQL.contains("sIndstCdx"));
        assertFalse(lsSQL.contains("sCategCd1"));
        assertFalse(lsSQL.contains("sModelIDx"));
        assertFalse(lsSQL.contains("sVrntIDxx"));
    }

    @Test
    public void quotesTheValues() {
        String lsSQL = PurchaseOrderSearch.unitQuery(BROWSE, null, "B'R", null, null, null, null);
        assertFalse(lsSQL.contains("'B'R'"));
    }

    @Test
    public void typedValueIsMatchedAgainstTheVariantOrColorColumn() {
        String[] laHeaders = PurchaseOrderSearch.UNIT_HEADERS.split("»");
        String[] laColumns = PurchaseOrderSearch.UNIT_COLUMNS.split("»");
        String[] laCriteria = PurchaseOrderSearch.UNIT_CRITERIA.split("»");
        assertEquals(laHeaders.length, laColumns.length);
        assertEquals(laHeaders.length, laCriteria.length);
        assertEquals("Variant", laHeaders[PurchaseOrderSearch.UNIT_VARIANT]);
        assertEquals("Color", laHeaders[PurchaseOrderSearch.UNIT_COLOR]);
    }

    @Test
    public void withoutAScreenNothingIsPicked() throws Exception {
        assertNull(new HeadlessUserPrompt().search(null, BROWSE, "x", "A", "a", "a", 0));
    }
}
