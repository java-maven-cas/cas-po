package ph.com.guanzongroup.cas.po.ui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import javafx.fxml.FXML;
import org.junit.Test;
import ph.com.guanzongroup.cas.po.controller.POCancellationBalance;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Detail;
import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;

/**
 * WI-0024 slice 3 (rules section 4, PC-SF-005): the PO line's received,
 * cancelled and outstanding quantities on the six PO Cancellation screens,
 * and the read-only price.
 */
public class POCancellationLineColumnsTest {

    private static final String[] SCREENS = {
        "POCancellation_Entry", "POCancellation_EntryAppliance",
        "POCancellation_Confirmation", "POCancellation_ConfirmationCar",
        "POCancellation_History", "POCancellation_HistoryAppliance"};

    private static final Class<?>[] CONTROLLERS = {
        POCancellation_EntryController.class, POCancellation_EntryControllerAppliance.class,
        POCancellation_ConfirmationController.class, POCancellation_ConfirmationControllerCar.class,
        POCancellation_HistoryController.class, POCancellation_HistoryControllerAppliance.class};

    private static Model_PO_Cancellation_Detail line(double fnOrdered, double fnReceived, double fnCancelled) throws Exception {
        Model_PO_Detail loPO = mock(Model_PO_Detail.class);
        when(loPO.getQuantity()).thenReturn(fnOrdered);
        when(loPO.getReceivedQuantity()).thenReturn(fnReceived);
        when(loPO.getCancelledQuantity()).thenReturn(fnCancelled);
        Model_PO_Cancellation_Detail loDetail = mock(Model_PO_Cancellation_Detail.class);
        doReturn("S001").when(loDetail).getStockId();
        doReturn(loPO).when(loDetail).PurchaseOrderDetail();
        return loDetail;
    }

    private static String fxml(String fsScreen) throws Exception {
        try (InputStream loIn = POCancellationLineColumnsTest.class.getResourceAsStream(fsScreen + ".fxml")) {
            assertNotNull(fsScreen, loIn);
            try (Scanner loScan = new Scanner(loIn, StandardCharsets.UTF_8.name()).useDelimiter("\\A")) {
                return loScan.hasNext() ? loScan.next() : "";
            }
        }
    }

    @Test
    public void quantitiesOfThePOLine() throws Exception {
        assertArrayEquals(new double[]{10, 2, 3, 5}, POCancellationLineColumns.quantities(line(10, 2, 3)), 0.0001);
    }

    @Test
    public void outstandingIsNeverNegative() throws Exception {
        assertArrayEquals(new double[]{10, 8, 4, 0}, POCancellationLineColumns.quantities(line(10, 8, 4)), 0.0001);
        assertEquals(0, POCancellationBalance.outstanding(10, 8, 4), 0.0001);
        assertEquals(7.5, POCancellationBalance.outstanding(10.0, null, "2.5"), 0.0001);
    }

    @Test
    public void cellText() throws Exception {
        Model_PO_Cancellation_Detail loLine = line(1200, 0, 200);
        assertEquals("0.00", POCancellationLineColumns.text(loLine, 1));
        assertEquals("200.00", POCancellationLineColumns.text(loLine, 2));
        assertEquals("1,000.00", POCancellationLineColumns.text(loLine, 3));
    }

    @Test
    public void anEmptyRowShowsBlank() throws Exception {
        Model_PO_Cancellation_Detail loEmpty = mock(Model_PO_Cancellation_Detail.class);
        assertEquals("", POCancellationLineColumns.text(loEmpty, 3));
        assertEquals("", POCancellationLineColumns.text(null, 1));
        assertArrayEquals(new double[]{0, 0, 0, 0}, POCancellationLineColumns.quantities(loEmpty), 0.0001);
    }

    @Test
    public void aLineThatCannotBeReadShowsBlank() throws Exception {
        Model_PO_Cancellation_Detail loDetail = mock(Model_PO_Cancellation_Detail.class);
        doReturn("S001").when(loDetail).getStockId();
        when(loDetail.PurchaseOrderDetail()).thenThrow(new java.sql.SQLException("offline"));
        assertEquals("", POCancellationLineColumns.text(loDetail, 3));
    }

    @Test
    public void everyScreenShowsTheThreeColumnsAfterTheOrderedQuantity() throws Exception {
        for (String lsScreen : SCREENS) {
            String lsFxml = fxml(lsScreen);
            int lnOrder = lsFxml.indexOf("fx:id=\"tblColDetailOrderQty\"");
            int lnReceived = lsFxml.indexOf("fx:id=\"tblColDetailReceivedQty\"");
            int lnCancelled = lsFxml.indexOf("fx:id=\"tblColDetailPOCancelQty\"");
            int lnOutstanding = lsFxml.indexOf("fx:id=\"tblColDetailOutstandingQty\"");
            assertTrue(lsScreen, lnOrder > 0 && lnOrder < lnReceived && lnReceived < lnCancelled && lnCancelled < lnOutstanding);
        }
    }

    @Test
    public void everyControllerHasTheThreeColumns() throws Exception {
        for (Class<?> loClass : CONTROLLERS) {
            for (String lsField : new String[]{"tblColDetailReceivedQty", "tblColDetailPOCancelQty", "tblColDetailOutstandingQty"}) {
                Field loField = loClass.getDeclaredField(lsField);
                assertNotNull(loClass.getSimpleName() + "." + lsField, loField.getAnnotation(FXML.class));
            }
        }
    }

    @Test
    public void thePriceIsReadOnlyOnEveryScreen() throws Exception {
        for (String lsScreen : SCREENS) {
            String lsFxml = fxml(lsScreen);
            int lnStart = lsFxml.indexOf("fx:id=\"tfCost\"");
            assertTrue(lsScreen, lnStart > 0);
            String lsTag = lsFxml.substring(lsFxml.lastIndexOf('<', lnStart), lsFxml.indexOf('>', lnStart));
            assertTrue(lsScreen, lsTag.contains("disable=\"true\""));
        }
    }
}
