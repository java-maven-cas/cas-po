package ph.com.guanzongroup.cas.po.controller;

import ph.com.guanzongroup.cas.po.validator.PurchaseOrderValidator;
import ph.com.guanzongroup.cas.po.validator.PurchaseOrder_MP;

/**
 * Purchase Order controller for the Mobile Phone industry (live Industry
 * code 00).
 *
 * <p>
 * Works like General Inventory ({@link PurchaseOrderGeneral}: same procedures,
 * search, printing and approval), as Motorcycle does, with the Mobile Phone
 * rules of {@link PurchaseOrder_MP} added (WI-0020 MP phase, owner decisions
 * 2026-12-11). Appliances stay a separate industry (owner 2026-12-11,
 * PO-ISS-04) and do not use this controller.</p>
 *
 * <p>
 * Replaces the earlier unused scaffold, which extended {@link PurchaseOrder}
 * with empty steps; it was never registered.</p>
 */
public class PurchaseOrderMP extends PurchaseOrderGeneral {

    @Override
    protected PurchaseOrderValidator createValidator() {
        return new PurchaseOrder_MP();
    }

    /**
     * Mobile Phone: the user who prepared or confirmed the PO cannot approve
     * it (owner 2026-12-11, as Motorcycle; PO-ISS-12, Internal Audit sign-off
     * pending).
     */
    @Override
    protected boolean isSelfApprovalAllowed() {
        return false;
    }
}
