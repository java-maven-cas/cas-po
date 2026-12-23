package ph.com.guanzongroup.cas.po.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.io.StringReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import javafx.fxml.FXML;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.xml.sax.InputSource;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenEntry;
import ph.com.guanzongroup.cas.po.controller.POCancellationReports.GroupBy;

/** WI-0024 slice 4: the cancellation printout button and the reports screen. */
public class POCancellationReportScreenTest {

    private static String fxml(String fsScreen) throws Exception {
        try (InputStream loIn = POCancellationReportScreenTest.class.getResourceAsStream(fsScreen + ".fxml")) {
            assertNotNull(fsScreen, loIn);
            try (Scanner loScan = new Scanner(loIn, StandardCharsets.UTF_8.name()).useDelimiter("\\A")) {
                return loScan.hasNext() ? loScan.next() : "";
            }
        }
    }

    @Test
    public void theConfirmationAndHistoryScreensPrint() throws Exception {
        String[] laScreens = {"POCancellation_Confirmation", "POCancellation_ConfirmationCar",
            "POCancellation_History", "POCancellation_HistoryAppliance"};
        Class<?>[] laControllers = {POCancellation_ConfirmationController.class, POCancellation_ConfirmationControllerCar.class,
            POCancellation_HistoryController.class, POCancellation_HistoryControllerAppliance.class};
        for (int lnCtr = 0; lnCtr < laScreens.length; lnCtr++) {
            String lsFxml = fxml(laScreens[lnCtr]);
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(lsFxml)));
            assertTrue(laScreens[lnCtr], lsFxml.contains("fx:id=\"btnPrint\""));
            assertTrue(laScreens[lnCtr] + " before Close",
                    lsFxml.indexOf("fx:id=\"btnPrint\"") < lsFxml.indexOf("fx:id=\"btnClose\""));
            Field loField = laControllers[lnCtr].getDeclaredField("btnPrint");
            assertNotNull(laControllers[lnCtr].getSimpleName(), loField.getAnnotation(FXML.class));
        }
    }

    @Test
    public void theReportScreenHasItsControls() throws Exception {
        String lsFxml = fxml("POCancellationReport");
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(lsFxml)));
        for (String lsId : new String[]{"AnchorMain", "apBrowse", "cmbReport", "dpDateFrom", "dpDateTo", "tfSearchIndustry",
            "tfSearchCategory", "tfSearchBranch", "tfSearchSupplier", "tfSearchOrderNo", "lblSource", "lblDescription",
            "btnPrint", "btnClose"}) {
            assertTrue(lsId, lsFxml.contains("fx:id=\"" + lsId + "\""));
            assertNotNull(lsId, POCancellationReportController.class.getDeclaredField(lsId).getAnnotation(FXML.class));
        }
    }

    @Test
    public void theReportScreenIsRegisteredUnderItsMenuObject() {
        ScreenEntry loFound = null;
        for (ScreenEntry loEntry : new PurchaseOrderScreens().getScreens()) {
            if (loEntry.getControllerClass() == POCancellationReportController.class) {
                loFound = loEntry;
            }
        }
        assertNotNull(loFound);
        assertTrue(loFound.getKeys().contains("ph.com.guanzongroup.integsys.views.POCancellationReportController"));
        assertEquals("/ph/com/guanzongroup/cas/po/ui/POCancellationReport.fxml", loFound.getFxml());
    }

    @Test
    public void everySummaryChoiceHasItsGrouping() {
        assertNull(POCancellationReportController.groupOf(POCancellationReportController.REGISTER));
        assertNull(POCancellationReportController.groupOf(POCancellationReportController.LINES));
        assertNull(POCancellationReportController.groupOf(null));
        int lnSummaries = 0;
        for (String lsChoice : POCancellationReportController.CHOICES) {
            GroupBy loGroup = POCancellationReportController.groupOf(lsChoice);
            if (loGroup != null) {
                lnSummaries++;
                assertTrue(lsChoice, POCancellationReportController.description(lsChoice).contains("confirmed"));
            }
        }
        assertEquals(GroupBy.values().length, lnSummaries);
        assertEquals(GroupBy.PO, POCancellationReportController.groupOf("Summary by PO"));
        assertTrue(POCancellationReportController.description("Summary by PO").contains("per PO,"));
    }

    @Test
    public void theMainAndGeneralIndustriesAreNotScoped() {
        String lsMain = System.getProperty("sys.main.industry");
        String lsGeneral = System.getProperty("sys.general.industry");
        try {
            System.setProperty("sys.main.industry", "09");
            System.setProperty("sys.general.industry", "10");
            assertTrue(!POCancellationReportController.isScoped("09"));
            assertTrue(!POCancellationReportController.isScoped("10"));
            assertTrue(POCancellationReportController.isScoped("01"));
        } finally {
            restore("sys.main.industry", lsMain);
            restore("sys.general.industry", lsGeneral);
        }
    }

    private static void restore(String fsKey, String fsValue) {
        if (fsValue == null) {
            System.clearProperty(fsKey);
        } else {
            System.setProperty(fsKey, fsValue);
        }
    }
}
