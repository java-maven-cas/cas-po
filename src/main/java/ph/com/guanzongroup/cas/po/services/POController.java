package ph.com.guanzongroup.cas.po.services;

import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.LogWrapper;
import ph.com.guanzongroup.cas.po.controller.POCancellation;

/**
 * PO Cancellation controller (cas-purchasing's POController). Each call gives
 * a new controller with the same setup; the old factory kept one per factory,
 * so hold on to the object for one cancellation.
 */
public class POController {

    private final GRiderCAS poGRider;
    private final LogWrapper poLogWrapper;

    public POController(GRiderCAS applicationDriver, LogWrapper logWrapper) {
        poGRider = applicationDriver;
        poLogWrapper = logWrapper;
    }

    public POCancellation POCancellation() {
        if (poGRider == null) {
            if (poLogWrapper != null) {
                poLogWrapper.severe("POController.POCancellation: Application driver is not set.");
            }
            return null;
        }
        POCancellation loObject = new POCancellation();
        loObject.setApplicationDriver(poGRider);
        loObject.setBranchCode(poGRider.getBranchCode());
        loObject.setVerifyEntryNo(true);
        loObject.setWithParent(false);
        loObject.setLogWrapper(poLogWrapper);
        return loObject;
    }
}
