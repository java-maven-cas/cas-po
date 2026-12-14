package ph.com.guanzongroup.cas.po.controller;

import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;
import ph.com.guanzongroup.cas.po.validator.PurchaseOrderValidator;
import ph.com.guanzongroup.cas.po.validator.PurchaseOrder_MC;

/**
 * Purchase Order controller for the Motorcycle industry (units and spare
 * parts).
 *
 * <p>
 * Works like General Inventory ({@link PurchaseOrderGeneral}: same procedures,
 * screens, search, printing and approval) with the Motorcycle rules of
 * {@link PurchaseOrder_MC} added (WI-0020 Phase A, APR-0009). Override a
 * procedure here only when Motorcycle works differently, e.g. the pre-owned
 * units (PO-ISS-33 / 34, still open).</p>
 */
public class PurchaseOrderMC extends PurchaseOrderGeneral {

    @Override
    protected PurchaseOrderValidator createValidator() {
        return new PurchaseOrder_MC();
    }

    /**
     * Motorcycle: the user who prepared or confirmed the PO cannot approve it
     * (WI-0020 Phase A2, APR-0009; Internal Audit sign-off pending, PO-ISS-12).
     */
    @Override
    protected boolean isSelfApprovalAllowed() {
        return false;
    }

    /**
     * Motorcycle: a new line starts with the first line's brand, so the user
     * need not search it again; it can still be changed (owner 2026-12-10).
     * A saved line keeps no brand of its own, so its item's brand is used.
     */
    @Override
    protected void prepareNewDetail(Model_PO_Detail foRow) {
        //spare parts screens (barcode only, no Brand field) switch it off
        if (!isBrandOnNewLines() || !isEmpty(foRow.getBrandId())) {
            return;
        }
        Model_PO_Detail loFirst = Detail(0);
        String lsBrand = loFirst.getBrandId();
        if (isEmpty(lsBrand) && !isEmpty(loFirst.getStockID())) {
            try {
                lsBrand = loFirst.Inventory().getBrandId();
            } catch (SQLException | GuanzonException ex) {
                //only a convenience: the line stays without a brand and the user picks it
                Logger.getLogger(PurchaseOrderMC.class.getName()).log(Level.WARNING,
                        "Unable to read the first line's brand", ex);
                return;
            }
        }
        if (!isEmpty(lsBrand)) {
            foRow.setBrandId(lsBrand);
        }
    }

    private static boolean isEmpty(String fsValue) {
        return fsValue == null || fsValue.trim().isEmpty();
    }
}
