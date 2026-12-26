package ph.com.guanzongroup.cas.po.controller;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;

/**
 * The one place that maps an industry to its Purchase Order controller.
 *
 * <p>
 * Each controller creates its own validator ({@code createValidator()}), so
 * this list also decides which rules an industry uses. Adding an industry is
 * one line here plus its controller/validator classes.</p>
 *
 * <p>
 * Use it through the factory, which also sets the controller up:
 * {@code new PurchaseOrderControllers(poApp, poLog).PurchaseOrder(industryId)}
 * (ph.com.guanzongroup.cas.po.services).</p>
 */
public final class PurchaseOrderRegistry {

    /**
     * Industry codes (sIndstCdx, live Industry table; see
     * PurchaseOrderStatus.IndustryCode). An empty code is not registered, so
     * that industry uses the default (General) until its controller is done.
     * Mobile Phone is "00" in the live table (WI-0020 MP phase, 2026-12-11).
     * Appliances stay a separate industry (owner 2026-12-11, PO-ISS-04), code
     * 11 (PurchaseOrderStatus.IndustryCode.APPLIANCES, owner 2026-12-12). Its
     * rules are not decided and PurchaseOrderAppliance is still a skeleton, so
     * APPLIANCE stays empty: 11 uses General until the Appliance phase.
     * Vehicle is three codes in the live table (Auto Group - Honda Cars 02,
     * Nissan 05, Any 06), all with the same controller (owner 2026-12-11).
     */
    public static final class IndustryCode {

        public static final String MOTORCYCLE = PurchaseOrderStatus.IndustryCode.MOTORCYCLE;
        public static final String MOBILE_PHONE = PurchaseOrderStatus.IndustryCode.MOBILEPHONE;
        public static final String VEHICLE_HONDA = PurchaseOrderStatus.IndustryCode.AUTO_GROUP_HONDA;
        public static final String VEHICLE_NISSAN = PurchaseOrderStatus.IndustryCode.AUTO_GROUP_NISSAN;
        public static final String VEHICLE_ANY = PurchaseOrderStatus.IndustryCode.AUTO_GROUP_ANY;
        public static final String SPARE_PARTS = "";
        public static final String APPLIANCE = "";

        private IndustryCode() {
        }
    }

    /** Controller for any industry not registered below. */
    private static final Supplier<PurchaseOrder> DEFAULT = PurchaseOrderGeneral::new;

    private static final Map<String, Supplier<PurchaseOrder>> CONTROLLERS;

    static {
        Map<String, Supplier<PurchaseOrder>> loMap = new HashMap<>();
        //Keep an industry commented out (it then uses General) until its
        //controller's TODOs are filled in.
        register(loMap, IndustryCode.MOTORCYCLE, PurchaseOrderMC::new);
        register(loMap, IndustryCode.MOBILE_PHONE, PurchaseOrderMP::new);
        register(loMap, IndustryCode.VEHICLE_HONDA, PurchaseOrderVehicle::new);
        register(loMap, IndustryCode.VEHICLE_NISSAN, PurchaseOrderVehicle::new);
        register(loMap, IndustryCode.VEHICLE_ANY, PurchaseOrderVehicle::new);
        register(loMap, IndustryCode.SPARE_PARTS, PurchaseOrderSP::new);
        register(loMap, IndustryCode.APPLIANCE, PurchaseOrderAppliance::new);
        CONTROLLERS = Collections.unmodifiableMap(loMap);
    }

    private PurchaseOrderRegistry() {
    }

    private static void register(Map<String, Supplier<PurchaseOrder>> foMap,
            String fsIndustryId, Supplier<PurchaseOrder> foController) {
        if (fsIndustryId == null || fsIndustryId.trim().isEmpty()) {
            return;
        }
        if (foMap.put(fsIndustryId, foController) != null) {
            throw new IllegalStateException("Industry " + fsIndustryId + " is registered twice.");
        }
    }

    /** New, uninitialized controller for the industry (General when not registered). */
    public static PurchaseOrder create(String fsIndustryId) {
        Supplier<PurchaseOrder> loController = fsIndustryId == null ? null : CONTROLLERS.get(fsIndustryId);
        return (loController != null ? loController : DEFAULT).get();
    }

    /**
     * Controller for the screens, which use the PurchaseOrderGeneral API: the
     * industry's own controller when it extends PurchaseOrderGeneral (e.g.
     * Motorcycle), otherwise General.
     */
    public static PurchaseOrderGeneral createGeneral(String fsIndustryId) {
        PurchaseOrder loController = create(fsIndustryId);
        return loController instanceof PurchaseOrderGeneral
                ? (PurchaseOrderGeneral) loController
                : new PurchaseOrderGeneral();
    }

    /** Whether the industry has its own controller. */
    public static boolean isRegistered(String fsIndustryId) {
        return fsIndustryId != null && CONTROLLERS.containsKey(fsIndustryId);
    }
}
