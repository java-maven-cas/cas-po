package ph.com.guanzongroup.cas.po.services;

import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.LogWrapper;
import ph.com.guanzongroup.cas.po.controller.PurchaseOrder;
import ph.com.guanzongroup.cas.po.controller.PurchaseOrderGeneral;
import ph.com.guanzongroup.cas.po.controller.PurchaseOrderRegistry;

/**
 * Factory for the new Purchase Order controllers
 * (ph.com.guanzongroup.cas.po.controller).
 *
 * <p>
 * Same setup as cas-purchasing's org.guanzon.cas.purchasing.services.PurchaseOrderControllers,
 * which stays as it is for the screens that still use the old controller.</p>
 *
 * <pre>
 * PurchaseOrderControllers loControllers = new PurchaseOrderControllers(poApp, poLogWrapper);
 * PurchaseOrderGeneral loPO = loControllers.PurchaseOrderGeneral();
 * loPO.InitTransaction();
 * loPO.NewTransaction();
 * </pre>
 */
public class PurchaseOrderControllers {

    private GRiderCAS poGRider;
    private LogWrapper poLogWrapper;

    private PurchaseOrderGeneral poGeneral;
    private final String psIndustryId;

    public PurchaseOrderControllers(GRiderCAS applicationDriver, LogWrapper logWrapper) {
        this(applicationDriver, logWrapper, null);
    }

    /**
     * Factory for a screen of one industry: {@link #PurchaseOrderGeneral()}
     * then returns that industry's controller when it is General-based (e.g.
     * Motorcycle, with its own rules), otherwise General.
     */
    public PurchaseOrderControllers(GRiderCAS applicationDriver, LogWrapper logWrapper, String industryId) {
        poGRider = applicationDriver;
        poLogWrapper = logWrapper;
        psIndustryId = industryId;
    }

    /**
     * General Inventory controller, or the industry's General-based controller
     * when the factory was made for an industry (one instance per factory).
     */
    public PurchaseOrderGeneral PurchaseOrderGeneral() {
        if (!hasDriver("PurchaseOrderGeneral")) {
            return null;
        }
        if (poGeneral == null) {
            poGeneral = setUp(PurchaseOrderRegistry.createGeneral(psIndustryId));
        }
        return poGeneral;
    }

    /**
     * New controller for an industry (see PurchaseOrderRegistry; General when
     * the industry has no controller of its own). A new instance per call.
     */
    public PurchaseOrder PurchaseOrder(String industryId) {
        if (!hasDriver("PurchaseOrder")) {
            return null;
        }
        return setUp(PurchaseOrderRegistry.create(industryId));
    }

    /** Same steps as the old factory. */
    private <T extends PurchaseOrder> T setUp(T foPO) {
        foPO.setApplicationDriver(poGRider);
        foPO.setBranchCode(poGRider.getBranchCode());
        foPO.setVerifyEntryNo(true);
        foPO.setWithParent(false);
        foPO.setLogWrapper(poLogWrapper);
        return foPO;
    }

    private boolean hasDriver(String fsMethod) {
        if (poGRider != null) {
            return true;
        }
        if (poLogWrapper != null) {
            poLogWrapper.severe("PurchaseOrderControllers." + fsMethod + ": Application driver is not set.");
        }
        return false;
    }
}
