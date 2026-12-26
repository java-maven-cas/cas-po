package ph.com.guanzongroup.cas.po.ui;

import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

/**
 * Lays out the item part of a PO screen for its {@link PurchaseOrderProfile}:
 * MC / Car pick items by Brand and Model (shown where Barcode and Description
 * are, which they don't use); units show the Variant in place of Category and
 * hide Measure; Car shows the Pre-Owned check box.
 */
final class PurchaseOrderProfileView {

    private PurchaseOrderProfileView() {
    }

    static void apply(PurchaseOrderProfile foProfile,
            Label lblBarcode, TextField tfBarcode, Label lblDescription, TextField tfDescription,
            Label lblBrand, TextField tfBrand, Label lblModel, TextField tfModel,
            Label lblCategory, TextField tfCategory, Label lblMeasure, TextField tfMeasure,
            Label lblVariant, TextField tfVariant, CheckBox chkbPreOwned) {
        if (!foProfile.hasBarcode()) {
            //Brand / Model take the Barcode / Description places
            show(false, tfBarcode, tfDescription, lblBrand, lblModel);
            lblBarcode.setText("Brand");
            lblDescription.setText("Model");
            GridPane.setConstraints(tfBrand, GridPane.getColumnIndex(tfBarcode) == null ? 0 : GridPane.getColumnIndex(tfBarcode),
                    rowOf(tfBarcode));
            GridPane.setConstraints(tfModel, GridPane.getColumnIndex(tfDescription) == null ? 0 : GridPane.getColumnIndex(tfDescription),
                    rowOf(tfDescription));
            Integer lnSpan = GridPane.getColumnSpan(tfDescription);
            if (lnSpan != null) {
                GridPane.setColumnSpan(tfModel, lnSpan);
            }
            tfModel.setMaxWidth(Double.MAX_VALUE);
        }
        boolean lbUnits = foProfile.isUnits();
        show(!lbUnits, lblCategory, tfCategory, lblMeasure, tfMeasure);
        show(lbUnits, lblVariant, tfVariant);
        show(foProfile.hasPreOwned(), chkbPreOwned);
    }

    private static int rowOf(Node foNode) {
        Integer lnRow = GridPane.getRowIndex(foNode);
        return lnRow == null ? 0 : lnRow;
    }

    static void show(boolean fbShow, Node... faNodes) {
        for (Node loNode : faNodes) {
            if (loNode != null) {
                loNode.setVisible(fbShow);
                loNode.setManaged(fbShow);
            }
        }
    }
}
