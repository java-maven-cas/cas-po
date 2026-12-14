package ph.com.guanzongroup.cas.po.controller;

import ph.com.guanzongroup.cas.po.validator.PurchaseOrderValidator;
import ph.com.guanzongroup.cas.po.validator.PurchaseOrder_Vehicle;

/**
 * Purchase Order controller for the Vehicle industries: Auto Group - Honda
 * Cars (02), Auto Group - Nissan (05) and Auto Group - Any (06), all with the
 * same rules (owner 2026-12-11).
 *
 * <p>
 * Works like Motorcycle ({@link PurchaseOrderMC}): no self-approval and the
 * first line's brand as the default on new lines, with the Vehicle rules of
 * {@link PurchaseOrder_Vehicle}. The PO can be marked pre-owned (cPreOwned);
 * the pre-owned handling itself is still open (PO-ISS-33 / 34). Override a
 * procedure here only when Vehicle works differently from Motorcycle.</p>
 */
public class PurchaseOrderVehicle extends PurchaseOrderMC {

    @Override
    protected PurchaseOrderValidator createValidator() {
        return new PurchaseOrder_Vehicle();
    }
}
