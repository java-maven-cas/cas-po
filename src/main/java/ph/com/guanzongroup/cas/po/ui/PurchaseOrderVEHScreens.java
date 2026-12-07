package ph.com.guanzongroup.cas.po.ui;

import org.guanzon.appdriver.agent.screen.ScreenEntry;
import org.guanzon.appdriver.agent.screen.ScreenProvider;

import java.util.Arrays;
import java.util.List;

/**
 * The screens cas-po offers to cas-app.
 *
 * <p>
 * Registered in
 * {@code META-INF/services/org.guanzon.appdriver.agent.screen.ScreenProvider}.
 * The menu keys are the integsys controllers the existing menu rows
 * (xxxSysMenuOthers.sObjectNm) point to, so the same menu opens the old
 * screens in integsys and the new ones in cas-app; the menu tables do not
 * change.</p>
 *
 * <p>
 * To move another menu item to cas-po, add its line here.</p>
 */
public class PurchaseOrderVEHScreens implements ScreenProvider {

    private static final String VIEWS = "/ph/com/guanzongroup/cas/po/ui/";
    private static final String INTEGSYS = "ph.com.guanzongroup.integsys.views.";

    @Override
    public String getModule() {
        return "cas-po";
    }

    @Override
    public List<ScreenEntry> getScreens() {
        return Arrays.asList(
                ScreenEntry.of(PurchaseOrderVEH_EntryController.class,
                        VIEWS + "PurchaseOrderVEH_Entry.fxml",
                        INTEGSYS + "PurchaseOrderVEH_EntryController"),
                ScreenEntry.of(PurchaseOrderVEH_LandingController.class,
                        VIEWS + "PurchaseOrderVEH_Landing.fxml",
                        INTEGSYS + "PurchaseOrderVEH_LandingController"),
                ScreenEntry.of(PurchaseOrderVEH_EntryController.class,
                        VIEWS + "PurchaseOrderVEH_History.fxml",
                        INTEGSYS + "PurchaseOrderVEH_HistoryController"));
    }
}