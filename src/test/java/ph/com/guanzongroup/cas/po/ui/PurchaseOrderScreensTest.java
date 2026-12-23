package ph.com.guanzongroup.cas.po.ui;

import java.util.ServiceLoader;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenEntry;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenProvider;
import org.junit.Test;

import static org.junit.Assert.*;

public class PurchaseOrderScreensTest {

    @Test
    public void providerIsRegistered() {
        boolean found = false;
        for (ScreenProvider provider : ServiceLoader.load(ScreenProvider.class)) {
            found |= provider instanceof PurchaseOrderScreens;
        }
        assertTrue(found);
    }

    @Test
    public void everyScreenHasItsFxml() {
        PurchaseOrderScreens screens = new PurchaseOrderScreens();
        assertEquals("cas-po", screens.getModule());
        assertEquals(36, screens.getScreens().size()); //28 + the units' PO cancellation (3) + MP's own 4 (2026-12-11) + the PO cancellation reports (WI-0024)
        for (ScreenEntry entry : screens.getScreens()) {
            assertNotNull(entry.getFxml(), PurchaseOrderScreens.class.getResource(entry.getFxml()));
            assertTrue(entry.getKeys().toString(), entry.getKeys().stream().anyMatch(k -> k.startsWith("ph.com.guanzongroup.integsys.views.")));
        }
    }

    @Test
    public void cancellationScreensUseTheirIntegsysMenuKeys() {
        java.util.Set<String> laKeys = new java.util.HashSet<>();
        for (ScreenEntry entry : new PurchaseOrderScreens().getScreens()) {
            laKeys.addAll(entry.getKeys());
        }
        for (String lsName : new String[]{"POCancellation_EntryController", "POCancellation_ConfirmationController", "POCancellation_HistoryController"}) {
            assertTrue(lsName, laKeys.contains("ph.com.guanzongroup.integsys.views." + lsName));
        }
    }

    @Test
    public void actionsMatchWhatTheScreensHide() throws Exception {
        //the keys declared for user access are the ones each screen passes to ScreenAccess
        java.io.File loDir = new java.io.File(System.getProperty("po.src", "src/main/java"), "ph/com/guanzongroup/cas/po/ui");
        org.junit.Assume.assumeTrue("sources not found from " + new java.io.File(".").getAbsolutePath(), loDir.isDirectory());
        for (ScreenEntry entry : new PurchaseOrderScreens().getScreens()) {
            if (!entry.getControllerClass().getSimpleName().startsWith("POCancellation")) {
                continue; //the PO screens declare PRINT/RECEIVE without hiding them (unchanged)
            }
            String lsSource = new String(java.nio.file.Files.readAllBytes(
                    new java.io.File(loDir, entry.getControllerClass().getSimpleName() + ".java").toPath()), "UTF-8");
            java.util.Set<String> laDeclared = new java.util.TreeSet<>();
            for (ph.com.guanzongroup.appdriver.agent.screen.ScreenAction action : entry.getActions()) {
                laDeclared.add(action.getKey());
            }
            java.util.Set<String> laUsed = new java.util.TreeSet<>();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\.action\\(\"([A-Z]+)\"").matcher(lsSource);
            while (m.find()) {
                laUsed.add(m.group(1));
            }
            assertEquals(entry.getControllerClass().getSimpleName(), laDeclared, laUsed);
        }
    }

    @Test
    public void everyIndustryPOCancellationMenuObjectOpensOneScreen() {
        java.util.Map<String, ScreenEntry> laKeys = new java.util.HashMap<>();
        for (ScreenEntry entry : new PurchaseOrderScreens().getScreens()) {
            for (String lsKey : entry.getKeys()) {
                assertNull("key twice: " + lsKey, laKeys.put(lsKey, entry));
            }
        }
        for (String lsScreen : new String[]{"POCancellation_EntryController", "POCancellation_ConfirmationController", "POCancellation_HistoryController"}) {
            for (String lsIndustry : new String[]{"", "Appliance", "Car", "Car_SP", "LP_Food", "MC", "MC_SP", "MP", "Monarch_Food"}) {
                assertNotNull(lsScreen + lsIndustry, laKeys.get("ph.com.guanzongroup.integsys.views." + lsScreen + lsIndustry));
            }
        }
    }
}
