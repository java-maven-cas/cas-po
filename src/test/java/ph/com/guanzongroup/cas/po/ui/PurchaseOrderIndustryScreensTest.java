package ph.com.guanzongroup.cas.po.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenEntry;
import org.junit.Test;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStaticData;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * The industries' PO screens (integsys PurchaseOrder_EntryMC, ...): every
 * integsys menu object opens a screen with the right profile.
 */
public class PurchaseOrderIndustryScreensTest {

    private static final String INTEGSYS = "ph.com.guanzongroup.integsys.views.PurchaseOrder_";
    private static final String[] STEPS = {"Entry", "Confirmation", "Approval", "History"};

    private static Map<String, ScreenEntry> byKey() {
        Map<String, ScreenEntry> laKeys = new HashMap<>();
        for (ScreenEntry entry : new PurchaseOrderScreens().getScreens()) {
            for (String lsKey : entry.getKeys()) {
                assertTrue("key twice: " + lsKey, laKeys.put(lsKey, entry) == null);
            }
        }
        return laKeys;
    }

    private static PurchaseOrderProfile profileOf(ScreenEntry foEntry) throws Exception {
        Object loScreen = foEntry.getControllerClass().getDeclaredConstructor().newInstance();
        for (Class<?> c = loScreen.getClass(); c != Object.class; c = c.getSuperclass()) {
            try {
                Field loField = c.getDeclaredField("poProfile");
                loField.setAccessible(true);
                return (PurchaseOrderProfile) loField.get(loScreen);
            } catch (NoSuchFieldException ignored) {
                //look in the parent
            }
        }
        throw new AssertionError("no profile in " + foEntry);
    }

    @Test
    public void everyIndustryMenuObjectOpensItsProfile() throws Exception {
        Map<String, ScreenEntry> laKeys = byKey();
        Object[][] laExpected = {
            {"", PurchaseOrderProfile.GENERAL},
            {"SPCar", PurchaseOrderProfile.SPARE_PARTS}, {"SPMC", PurchaseOrderProfile.SPARE_PARTS},
            {"MonarchHospitality", PurchaseOrderProfile.SPARE_PARTS},
            {"MC", PurchaseOrderProfile.UNITS}, {"Car", PurchaseOrderProfile.UNITS_PRE_OWNED},
            {"MP", PurchaseOrderProfile.UNITS_BARCODE}, {"Appliances", PurchaseOrderProfile.UNITS_BARCODE},
            {"LP", PurchaseOrderProfile.FOOD}, {"MonarchFood", PurchaseOrderProfile.FOOD}};
        for (String lsStep : STEPS) {
            for (Object[] laRow : laExpected) {
                String lsKey = INTEGSYS + lsStep + laRow[0] + "Controller";
                ScreenEntry loEntry = laKeys.get(lsKey);
                assertNotNull(lsKey, loEntry);
                assertEquals(lsKey, laRow[1], profileOf(loEntry));
            }
        }
    }

    @Test
    public void otherIndustryScreensShareTheGeneralLayoutsAndActions() {
        Map<String, ScreenEntry> laKeys = byKey();
        for (String lsStep : STEPS) {
            ScreenEntry loGeneral = laKeys.get(INTEGSYS + lsStep + "Controller");
            for (String lsIndustry : new String[]{"SPCar", "Appliances", "LP", "MonarchFood"}) { //MC, MP and Vehicle (Car) have their own screens (below)
                ScreenEntry loIndustry = laKeys.get(INTEGSYS + lsStep + lsIndustry + "Controller");
                assertEquals(loGeneral.getFxml(), loIndustry.getFxml());
                assertEquals(loGeneral.getActions().size(), loIndustry.getActions().size());
                assertTrue(loGeneral.getControllerClass().isAssignableFrom(loIndustry.getControllerClass()));
            }
        }
    }

    /** Motorcycle has its own controllers and layouts (WI-0020, owner decision 2026-12-08). */
    @Test
    public void motorcycleHasItsOwnScreens() throws Exception {
        Map<String, ScreenEntry> laKeys = byKey();
        Class<?>[] laControllers = {PurchaseOrderMC_EntryController.class, PurchaseOrderMC_ConfirmationController.class,
            PurchaseOrderMC_ApprovalController.class, PurchaseOrderMC_HistoryController.class};
        for (int lnCtr = 0; lnCtr < STEPS.length; lnCtr++) {
            ScreenEntry loGeneral = laKeys.get(INTEGSYS + STEPS[lnCtr] + "Controller");
            ScreenEntry loMC = laKeys.get(INTEGSYS + STEPS[lnCtr] + "MCController");
            assertEquals(laControllers[lnCtr], loMC.getControllerClass());
            assertEquals("/ph/com/guanzongroup/cas/po/ui/PurchaseOrderMC_" + STEPS[lnCtr] + ".fxml", loMC.getFxml());
            assertEquals(actionKeys(loGeneral), actionKeys(loMC));
            //the MC layout keeps every field the copied controller injects
            Map<String, Element> laGeneral = nodesById(loGeneral.getFxml());
            Map<String, Element> laMC = nodesById(loMC.getFxml());
            assertEquals(loMC.getFxml(), laGeneral.keySet(), laMC.keySet());
            //no transaction loaded yet: the status reads UNKNOWN, as the controllers set it when clearing
            assertEquals("UNKNOWN", laMC.get("lblTransactionStatus").getAttribute("text"));
            assertEquals("UNKNOWN", laGeneral.get("lblTransactionStatus").getAttribute("text"));
            //rows: Brand, Model, Variant (wide), then Color | Inv. Type; Barcode, Description, Category, Measure hidden
            assertEquals("3", laMC.get("tfBrand").getAttribute("GridPane.rowIndex"));
            assertEquals("4", laMC.get("tfModel").getAttribute("GridPane.rowIndex"));
            //Brand, Model and Variant: same column, same wide width (owner, 2026-12-08)
            for (String lsId : new String[]{"tfBrand", "tfModel", "tfVariant"}) {
                assertEquals(lsId, "2", laMC.get(lsId).getAttribute("GridPane.columnIndex"));
                assertEquals(lsId, "5", laMC.get(lsId).getAttribute("GridPane.columnSpan"));
                assertEquals(lsId, "1.7976931348623157E308", laMC.get(lsId).getAttribute("maxWidth"));
            }
            for (String lsId : new String[]{"lblBarcode", "tfBarcode", "lblDescription", "tfDescription",
                "lblCategory", "tfCategory", "lblMeasure", "tfMeasure", "chkbPreOwned"}) {
                assertEquals(lsId, "false", laMC.get(lsId).getAttribute("visible"));
            }
            assertEquals("", laMC.get("tfVariant").getAttribute("visible"));
            //standard look: CSS classes, no inline orange borders or fills, MC and General (cas-ui-and-coding-standards §4)
            for (String lsLayout : new String[]{loMC.getFxml(), loGeneral.getFxml()}) {
            try (InputStream loIn = PurchaseOrderIndustryScreensTest.class.getResourceAsStream(lsLayout)) {
                String lsFxml = new String(loIn.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                assertFalse(lsLayout, lsFxml.contains("-fx-border-color: orange") || lsFxml.contains("-fx-background-color: FF8201"));
            }
            }
            assertEquals("5", laMC.get("tfVariant").getAttribute("GridPane.rowIndex"));
            assertEquals("6", laMC.get("tfColor").getAttribute("GridPane.rowIndex"));
            assertEquals("6", laMC.get("tfInventoryType").getAttribute("GridPane.rowIndex"));
            //Entry: Brand, Model, Variant and Color are typed in and searched (owner 2026-12-08);
            //the controller enables them per line, so only editable="false" would block them
            if ("Entry".equals(STEPS[lnCtr])) {
                for (String lsId : new String[]{"tfBrand", "tfModel", "tfVariant", "tfColor"}) {
                    assertFalse(lsId + " is read-only", "false".equals(laMC.get(lsId).getAttribute("editable")));
                }
            }
        }
    }

    /**
     * Mobile Phone has its own controllers and layouts (WI-0020 MP phase, owner
     * 2026-12-11): copies of the General screens with the barcode profile and
     * the bundle / promo information (sAddlInfo, PO-BR-030).
     */
    @Test
    public void mobilePhoneHasItsOwnScreens() throws Exception {
        Map<String, ScreenEntry> laKeys = byKey();
        Class<?>[] laControllers = {PurchaseOrderMP_EntryController.class, PurchaseOrderMP_ConfirmationController.class,
            PurchaseOrderMP_ApprovalController.class, PurchaseOrderMP_HistoryController.class};
        java.util.Set<String> laAdded = new java.util.HashSet<>(java.util.Arrays.asList("lblAddlInfo", "tfAddlInfo", "tblAddlInfoDetail"));
        for (int lnCtr = 0; lnCtr < STEPS.length; lnCtr++) {
            ScreenEntry loGeneral = laKeys.get(INTEGSYS + STEPS[lnCtr] + "Controller");
            ScreenEntry loMP = laKeys.get(INTEGSYS + STEPS[lnCtr] + "MPController");
            assertEquals(laControllers[lnCtr], loMP.getControllerClass());
            assertEquals("/ph/com/guanzongroup/cas/po/ui/PurchaseOrderMP_" + STEPS[lnCtr] + ".fxml", loMP.getFxml());
            assertEquals(actionKeys(loGeneral), actionKeys(loMP));
            //the MP layout keeps every General field and adds only the bundle / promo ones
            Map<String, Element> laGeneral = nodesById(loGeneral.getFxml());
            Map<String, Element> laMP = nodesById(loMP.getFxml());
            java.util.Set<String> laExpected = new java.util.HashSet<>(laGeneral.keySet());
            laExpected.addAll(laAdded);
            assertEquals(loMP.getFxml(), laExpected, laMP.keySet());
            //each added node is injected into the controller
            for (String lsId : laAdded) {
                assertNotNull(lsId, laControllers[lnCtr].getDeclaredField(lsId).getAnnotation(javafx.fxml.FXML.class));
            }
            //own line under the item fields, as wide as the item fields
            assertEquals("6", laMP.get("tfAddlInfo").getAttribute("GridPane.rowIndex"));
            assertEquals("2", laMP.get("tfAddlInfo").getAttribute("GridPane.columnIndex"));
            //History only shows it
            assertEquals(STEPS[lnCtr], "History".equals(STEPS[lnCtr]), "false".equals(laMP.get("tfAddlInfo").getAttribute("editable")));
            assertEquals(PurchaseOrderProfile.UNITS_BARCODE, profileOf(loMP));
        }
        //Appliances stay on the shared barcode screens (a separate industry, owner 2026-12-11)
        assertEquals(PurchaseOrderIndustryScreens.EntryUnitsBarcode.class,
                laKeys.get(INTEGSYS + "EntryAppliancesController").getControllerClass());
    }
    /**
     * Vehicle (integsys Car; Auto Group 02 / 05 / 06) has its own controllers
     * and layouts (WI-0020 Vehicle phase, owner 2026-12-11): copies of the
     * Motorcycle screens with the pre-owned units profile and the Pre-Owned
     * check box shown.
     */
    @Test
    public void vehicleHasItsOwnScreens() throws Exception {
        Map<String, ScreenEntry> laKeys = byKey();
        Class<?>[] laControllers = {PurchaseOrderVehicle_EntryController.class, PurchaseOrderVehicle_ConfirmationController.class,
            PurchaseOrderVehicle_ApprovalController.class, PurchaseOrderVehicle_HistoryController.class};
        for (int lnCtr = 0; lnCtr < STEPS.length; lnCtr++) {
            ScreenEntry loMC = laKeys.get(INTEGSYS + STEPS[lnCtr] + "MCController");
            ScreenEntry loCar = laKeys.get(INTEGSYS + STEPS[lnCtr] + "CarController");
            assertEquals(laControllers[lnCtr], loCar.getControllerClass());
            assertEquals("/ph/com/guanzongroup/cas/po/ui/PurchaseOrderVehicle_" + STEPS[lnCtr] + ".fxml", loCar.getFxml());
            assertEquals(actionKeys(loMC), actionKeys(loCar));
            assertEquals(PurchaseOrderProfile.UNITS_PRE_OWNED, profileOf(loCar));
            //same fields and places as the MC layout; only Pre-Owned is shown
            Map<String, Element> laMC = nodesById(loMC.getFxml());
            Map<String, Element> laCar = nodesById(loCar.getFxml());
            assertEquals(loCar.getFxml(), laMC.keySet(), laCar.keySet());
            for (String lsId : new String[]{"tfBrand", "tfModel", "tfVariant", "tfColor", "tfInventoryType"}) {
                assertEquals(lsId, laMC.get(lsId).getAttribute("GridPane.rowIndex"), laCar.get(lsId).getAttribute("GridPane.rowIndex"));
                assertEquals(lsId, laMC.get(lsId).getAttribute("GridPane.columnIndex"), laCar.get(lsId).getAttribute("GridPane.columnIndex"));
            }
            Element loPreOwned = laCar.get("chkbPreOwned");
            assertFalse("false".equals(loPreOwned.getAttribute("visible")));
            assertFalse("false".equals(loPreOwned.getAttribute("managed")));
            assertEquals("10", loPreOwned.getAttribute("GridPane.columnIndex"));
            assertEquals("2", loPreOwned.getAttribute("GridPane.rowIndex"));
            for (String lsId : new String[]{"lblBarcode", "tfBarcode", "lblDescription", "tfDescription",
                "lblCategory", "tfCategory", "lblMeasure", "tfMeasure"}) {
                assertEquals(lsId, "false", laCar.get(lsId).getAttribute("visible"));
            }
        }
    }

    private static java.util.List<String> actionKeys(ScreenEntry foEntry) {
        java.util.List<String> laKeys = new java.util.ArrayList<>();
        foEntry.getActions().forEach(loAction -> laKeys.add(loAction.getKey()));
        return laKeys;
    }

    private static Map<String, Element> nodesById(String fsFxml) throws Exception {
        try (InputStream loIn = PurchaseOrderIndustryScreensTest.class.getResourceAsStream(fsFxml)) {
            assertNotNull(fsFxml, loIn);
            DocumentBuilderFactory loFactory = DocumentBuilderFactory.newInstance();
            loFactory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            NodeList laNodes = loFactory.newDocumentBuilder().parse(loIn).getElementsByTagName("*");
            Map<String, Element> laIds = new HashMap<>();
            for (int lnCtr = 0; lnCtr < laNodes.getLength(); lnCtr++) {
                Element loNode = (Element) laNodes.item(lnCtr);
                if (loNode.hasAttribute("fx:id")) {
                    assertTrue("fx:id twice: " + loNode.getAttribute("fx:id"), laIds.put(loNode.getAttribute("fx:id"), loNode) == null);
                }
            }
            return laIds;
        }
    }

    @Test
    public void profilesKeepTheIntegsysDifferences() {
        //print-outs as in each integsys copy
        assertEquals(PurchaseOrderStaticData.Printing_CARSp_MCSp_General, PurchaseOrderProfile.GENERAL.getPrintType());
        assertEquals(PurchaseOrderStaticData.Printing_CARSp_MCSp_General, PurchaseOrderProfile.SPARE_PARTS.getPrintType());
        assertEquals(PurchaseOrderStaticData.Printing_CAR_MC_MPUnit_Appliance, PurchaseOrderProfile.UNITS.getPrintType());
        assertEquals(PurchaseOrderStaticData.Printing_CAR_MC_MPUnit_Appliance, PurchaseOrderProfile.UNITS_BARCODE.getPrintType());
        assertEquals(PurchaseOrderStaticData.Printing_Pedritos, PurchaseOrderProfile.FOOD.getPrintType());
        //only General looks up projects; only Car has Pre-Owned
        for (PurchaseOrderProfile loProfile : PurchaseOrderProfile.values()) {
            assertEquals(loProfile.name(), loProfile == PurchaseOrderProfile.GENERAL, loProfile.hasProjectLookup());
            assertEquals(loProfile.name(), loProfile == PurchaseOrderProfile.UNITS_PRE_OWNED, loProfile.hasPreOwned());
        }
        //MC / Car pick items by brand and model; MP / Appliances by barcode and brand / model
        assertFalse(PurchaseOrderProfile.UNITS.hasBarcode());
        assertTrue(PurchaseOrderProfile.UNITS.searchesBrandModel());
        assertTrue(PurchaseOrderProfile.UNITS_BARCODE.hasBarcode());
        assertTrue(PurchaseOrderProfile.UNITS_BARCODE.searchesBrandModel());
        assertFalse(PurchaseOrderProfile.GENERAL.searchesBrandModel());
        assertFalse(PurchaseOrderProfile.SPARE_PARTS.isUnits());
    }

    @Test
    public void quantities() {
        assertEquals(12.0, PurchaseOrderProfile.GENERAL.parseQuantity("12.75"), 0);
        assertEquals("12", PurchaseOrderProfile.GENERAL.formatQuantity(12));
        //Food: whole quantities too (owner 2026-12-12: split / merge handles the unit of measure)
        assertFalse(PurchaseOrderProfile.FOOD.isDecimalQuantity());
        assertEquals(1234.0, PurchaseOrderProfile.FOOD.parseQuantity("1,234.50"), 0);
        assertEquals("1234", PurchaseOrderProfile.FOOD.formatQuantity(1234));
        assertEquals(0, PurchaseOrderProfile.FOOD.parseQuantity(""), 0);
        for (PurchaseOrderProfile loProfile : PurchaseOrderProfile.values()) {
            assertFalse(loProfile.name(), loProfile.isDecimalQuantity());
        }
        assertEquals(0, PurchaseOrderProfile.GENERAL.parseQuantity("abc"), 0);
    }
}
