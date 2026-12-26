package ph.com.guanzongroup.cas.po.services;

import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Detail;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Master;

/**
 * PO Cancellation models (cas-purchasing's POModels). Each call gives a new
 * model; the old factory kept one per factory.
 */
public class POModels {

    private final GRiderCAS poGRider;

    public POModels(GRiderCAS applicationDriver) {
        this.poGRider = applicationDriver;
    }

    public Model_PO_Cancellation_Master POCancellationMaster() {
        if (poGRider == null) {
            return null;
        }
        Model_PO_Cancellation_Master loModel = new Model_PO_Cancellation_Master();
        loModel.setApplicationDriver(poGRider);
        loModel.setXML("Model_PO_Cancellation_Master");
        loModel.setTableName("PO_Cancellation_Master");
        loModel.initialize();
        return loModel;
    }

    public Model_PO_Cancellation_Detail POCancellationDetail() {
        if (poGRider == null) {
            return null;
        }
        Model_PO_Cancellation_Detail loModel = new Model_PO_Cancellation_Detail();
        loModel.setApplicationDriver(poGRider);
        loModel.setXML("Model_PO_Cancellation_Detail");
        loModel.setTableName("PO_Cancellation_Detail");
        loModel.initialize();
        return loModel;
    }
}
