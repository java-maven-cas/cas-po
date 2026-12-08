package ph.com.guanzongroup.cas.po.services;

import org.guanzon.appdriver.base.GRiderCAS;
import org.guanzon.appdriver.base.GuanzonException;
import org.guanzon.appdriver.base.LogWrapper;
import org.guanzon.cas.parameter.Barangay;
import ph.com.guanzongroup.cas.po.controller.*;

import java.sql.SQLException;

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
    private PurchaseOrderMC poMC;
    private PurchaseOrderVEH poVEH;
    private PurchaseOrderMCSP poMCSP;
    private PurchaseOrderMP poMP;
    private PurchaseOrderVEHSP poVEHSP;
    private SendMailMaster poSendMailMaster;

    public PurchaseOrderControllers(GRiderCAS applicationDriver, LogWrapper logWrapper) {
        poGRider = applicationDriver;
        poLogWrapper = logWrapper;
    }

    /** General Inventory controller (one instance per factory). */
    public PurchaseOrderGeneral PurchaseOrderGeneral() {
        if (!hasDriver("PurchaseOrderGeneral")) {
            return null;
        }
        if (poGeneral == null) {
            poGeneral = setUp(new PurchaseOrderGeneral());
        }
        return poGeneral;
    }
    /** MC Inventory controller (one instance per factory). */
    public PurchaseOrderMC PurchaseOrderMC() {
        if (!hasDriver("PurchaseOrderMC")) {
            return null;
        }
        if (poMC == null) {
            poMC = setUp(new PurchaseOrderMC());
        }
        return poMC;
    }
    /** MC SP Inventory controller (one instance per factory). */
    public PurchaseOrderMCSP PurchaseOrderMCSP() {
        if (!hasDriver("PurchaseOrderMCSP")) {
            return null;
        }
        if (poMCSP == null) {
            poMCSP = setUp(new PurchaseOrderMCSP());
        }
        return poMCSP;
    }

    /** MP Inventory controller (one instance per factory). */
    public PurchaseOrderMP PurchaseOrderMP() {
        if (!hasDriver("PurchaseOrderMP")) {
            return null;
        }
        if (poMP == null) {
            poMP = setUp(new PurchaseOrderMP());
        }
        return poMP;
    }

    /** VEH Inventory controller (one instance per factory). */
    public PurchaseOrderVEH PurchaseOrderVEH() {
        if (!hasDriver("PurchaseOrderVEH")) {
            return null;
        }
        if (poVEH == null) {
            poVEH = setUp(new PurchaseOrderVEH());
        }
        return poVEH;
    }

    /** VEHSP Inventory controller (one instance per factory). */
    public PurchaseOrderVEHSP PurchaseOrderVEHSP() {
        if (!hasDriver("PurchaseOrderVEHSP")) {
            return null;
        }
        if (poVEHSP == null) {
            poVEHSP = setUp(new PurchaseOrderVEHSP());
        }
        return poVEHSP;
    }

    public SendMailMaster SendMailMaster() throws SQLException, GuanzonException {
        if (poGRider == null) {
            poLogWrapper.severe("PurchaseOrderControllers.SendMailMaster: Application driver is not set.");
            return null;
        }

        if (poSendMailMaster != null) {
            return poSendMailMaster;
        }

        poSendMailMaster = new SendMailMaster();
        poSendMailMaster.setApplicationDriver(poGRider);
        poSendMailMaster.setWithParentClass(false);
        poSendMailMaster.setLogWrapper(poLogWrapper);
        poSendMailMaster.initialize();
        poSendMailMaster.newRecord();
        return poSendMailMaster;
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
