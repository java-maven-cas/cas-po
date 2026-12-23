package ph.com.guanzongroup.cas.po.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import javafx.fxml.FXML;
import org.junit.Test;

/**
 * WI-0024 slice 3 (PC-BR-032): every PO Cancellation screen has the
 * Information and Attachments tabs, and its controller the attachment fields.
 */
public class POCancellationAttachmentsPaneTest {

    private static final String[] SCREENS = {
        "POCancellation_Entry", "POCancellation_EntryAppliance",
        "POCancellation_Confirmation", "POCancellation_ConfirmationCar",
        "POCancellation_History", "POCancellation_HistoryAppliance"};

    private static final Class<?>[] CONTROLLERS = {
        POCancellation_EntryController.class, POCancellation_EntryControllerAppliance.class,
        POCancellation_ConfirmationController.class, POCancellation_ConfirmationControllerCar.class,
        POCancellation_HistoryController.class, POCancellation_HistoryControllerAppliance.class};

    private static final String[] IDS = {
        "tabInformation", "tabAttachments", "tblAttachments", "tblRowNoAttachment", "tblFileNameAttachment",
        "tfAttachmentNo", "cmbAttachmentType", "stackPane1", "imageView",
        "btnAddAttachment", "btnRemoveAttachment", "btnDownloadAttachment", "btnArrowLeft", "btnArrowRight"};

    private static String fxml(String fsScreen) throws Exception {
        try (InputStream loIn = POCancellationAttachmentsPaneTest.class.getResourceAsStream(fsScreen + ".fxml")) {
            assertNotNull(fsScreen, loIn);
            try (Scanner loScan = new Scanner(loIn, StandardCharsets.UTF_8.name()).useDelimiter("\\A")) {
                return loScan.hasNext() ? loScan.next() : "";
            }
        }
    }

    @Test
    public void everyScreenHasTheAttachmentsTab() throws Exception {
        for (String lsScreen : SCREENS) {
            String lsFxml = fxml(lsScreen);
            for (String lsId : IDS) {
                assertTrue(lsScreen + " " + lsId, lsFxml.contains("fx:id=\"" + lsId + "\""));
            }
            for (String lsImport : new String[]{"Tab", "TabPane", "ComboBox"}) {
                assertTrue(lsScreen + " import " + lsImport, lsFxml.contains("<?import javafx.scene.control." + lsImport + "?>"));
            }
            assertTrue(lsScreen + " image import", lsFxml.contains("<?import javafx.scene.image.ImageView?>"));
            assertTrue(lsScreen + " information first",
                    lsFxml.indexOf("fx:id=\"tabInformation\"") < lsFxml.indexOf("fx:id=\"tabAttachments\""));
            assertTrue(lsScreen + " lines on the information tab",
                    lsFxml.indexOf("fx:id=\"tblViewDetails\"") < lsFxml.indexOf("fx:id=\"tabAttachments\""));
        }
    }

    @Test
    public void everyControllerHasTheAttachmentFields() throws Exception {
        for (Class<?> loClass : CONTROLLERS) {
            for (String lsId : IDS) {
                if (lsId.startsWith("tab")) {
                    continue;
                }
                Field loField = loClass.getDeclaredField(lsId);
                assertNotNull(loClass.getSimpleName() + "." + lsId, loField.getAnnotation(FXML.class));
            }
            assertNotNull(loClass.getDeclaredField("poAttachmentsPane"));
        }
    }

    @Test
    public void everyScreenIsWellFormedWithUniqueIds() throws Exception {
        for (String lsScreen : SCREENS) {
            String lsFxml = fxml(lsScreen);
            javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new org.xml.sax.InputSource(new java.io.StringReader(lsFxml)));
            java.util.Set<String> loIds = new java.util.HashSet<>();
            java.util.regex.Matcher loId = java.util.regex.Pattern.compile("fx:id=\"(\\w+)\"").matcher(lsFxml);
            while (loId.find()) {
                assertTrue(lsScreen + " duplicate " + loId.group(1), loIds.add(loId.group(1)));
            }
        }
    }

    @Test
    public void typeCodes() {
        assertEquals("0000", POCancellationAttachmentsPane.typeCode(0));
        assertEquals("0003", POCancellationAttachmentsPane.typeCode(3));
        assertEquals(3, POCancellationAttachmentsPane.typeIndex("0003", 5));
        assertEquals(0, POCancellationAttachmentsPane.typeIndex(null, 5));
        assertEquals(0, POCancellationAttachmentsPane.typeIndex("0009", 5));
        assertEquals(0, POCancellationAttachmentsPane.typeIndex("x", 5));
    }
}
