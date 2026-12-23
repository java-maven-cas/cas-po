package ph.com.guanzongroup.cas.po.ui;

import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.control.TableColumn;
import ph.com.guanzongroup.appdriver.base.CommonUtils;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Detail;
import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;

/**
 * WI-0024 slice 3 (rules section 4, PC-SF-005): the PO line's received,
 * cancelled and outstanding quantities on the six PO Cancellation screens.
 * The quantities are the PO line's as stored now: for a confirmed
 * cancellation, "Cancelled" includes its own quantity.
 */
final class POCancellationLineColumns {

    private static final String NUMBER = "###,##0.00";
    private static final String RIGHT = "-fx-alignment: CENTER-RIGHT; -fx-padding: 0 5 0 0;";

    private POCancellationLineColumns() {
    }

    /** Ordered, received, cancelled on the PO line and what is still outstanding. */
    static double[] quantities(Model_PO_Cancellation_Detail foDetail) throws Exception {
        if (foDetail == null || foDetail.getStockId() == null || foDetail.getStockId().isEmpty()) {
            return new double[]{0, 0, 0, 0};
        }
        Model_PO_Detail loLine = foDetail.PurchaseOrderDetail();
        double lnOrdered = number(loLine.getQuantity());
        double lnReceived = number(loLine.getReceivedQuantity());
        double lnCancelled = number(loLine.getCancelledQuantity());
        return new double[]{lnOrdered, lnReceived, lnCancelled, Math.max(0, lnOrdered - (lnReceived + lnCancelled))};
    }

    /** The cell text of one quantity (1 received, 2 cancelled, 3 outstanding); blank when it cannot be read. */
    static String text(Model_PO_Cancellation_Detail foDetail, int fnIndex) {
        try {
            if (foDetail == null || foDetail.getStockId() == null || foDetail.getStockId().isEmpty()) {
                return "";
            }
            return CommonUtils.NumberFormat(quantities(foDetail)[fnIndex], NUMBER);
        } catch (Exception ex) {
            //shown as blank; the error is logged, never swallowed silently
            Logger.getLogger(POCancellationLineColumns.class.getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            return "";
        }
    }

    /** Sets the three columns' alignment and values. */
    static void bind(TableColumn<Model_PO_Cancellation_Detail, String> foReceived,
            TableColumn<Model_PO_Cancellation_Detail, String> foCancelled,
            TableColumn<Model_PO_Cancellation_Detail, String> foOutstanding) {
        foReceived.setStyle(RIGHT);
        foCancelled.setStyle(RIGHT);
        foOutstanding.setStyle(RIGHT);
        foReceived.setCellValueFactory(loCell -> new SimpleStringProperty(text(loCell.getValue(), 1)));
        foCancelled.setCellValueFactory(loCell -> new SimpleStringProperty(text(loCell.getValue(), 2)));
        foOutstanding.setCellValueFactory(loCell -> new SimpleStringProperty(text(loCell.getValue(), 3)));
    }

    private static double number(Object foValue) {
        return foValue == null ? 0 : Double.parseDouble(String.valueOf(foValue));
    }
}
