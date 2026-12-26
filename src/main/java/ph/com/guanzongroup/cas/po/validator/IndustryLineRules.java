package ph.com.guanzongroup.cas.po.validator;

import java.util.List;
import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;
import org.json.simple.JSONObject;

/**
 * The line and reason rules the project owner decided for every industry
 * (APR-0009) and switched on per industry as it rolls out: Motorcycle first,
 * then Mobile Phone (owner 2026-12-11: "MP now, others later"). General and
 * the industries not rolled out yet do not use them.
 * <ul>
 * <li>a PO is either all direct lines or all sourced lines (no mixing, PO-ISS-18);</li>
 * <li>a direct PO needs the reason in Remarks (PO-BR-005, PO-ISS-06);</li>
 * <li>every line needs a unit price above zero (PO-BR-011, PO-ISS-18);</li>
 * <li>optionally, quantities in whole units (Motorcycle).</li>
 * </ul>
 * Rows with no item are ignored (they are dropped before saving). An error
 * about one line carries "tableRow", the line to select.
 */
final class IndustryLineRules {

    private IndustryLineRules() {
    }

    static JSONObject check(PurchaseOrderValidator foRules, boolean fbWholeUnits) {
        List<Model_PO_Detail> laDetail = foRules.getDetails();
        int lnFirstRow = -1;
        boolean lbFirstDirect = false;

        for (int lnRow = 0; lnRow < laDetail.size(); lnRow++) {
            Model_PO_Detail loDetail = laDetail.get(lnRow);
            if (PurchaseOrderValidator.isEmpty(loDetail.getStockID())) {
                continue;
            }

            boolean lbDirect = PurchaseOrderValidator.isEmpty(loDetail.getSouceNo());
            if (lnFirstRow == -1) {
                lnFirstRow = lnRow;
                lbFirstDirect = lbDirect;
            } else if (lbDirect != lbFirstDirect) {
                return lineError(lnRow, "A purchase order cannot mix direct items with items from a"
                        + " stock request or quotation. Put them in separate purchase orders.");
            }

            if (PurchaseOrderValidator.money(loDetail.getUnitPrice()).signum() <= 0) {
                return lineError(lnRow, "Row " + (lnRow + 1) + ": the unit price must be greater than zero.");
            }

            if (fbWholeUnits) {
                double lnQuantity = PurchaseOrderValidator.num(loDetail.getQuantity());
                if (lnQuantity != Math.rint(lnQuantity)) {
                    return lineError(lnRow, "Row " + (lnRow + 1) + ": the quantity must be in whole units.");
                }
            }
        }

        if (lnFirstRow != -1 && lbFirstDirect && PurchaseOrderValidator.isEmpty(foRules.poMaster.getRemarks())) {
            return PurchaseOrderValidator.error("A direct purchase order needs a reason. Please enter it in Remarks.");
        }
        return PurchaseOrderValidator.success();
    }

    private static JSONObject lineError(int fnRow, String fsMessage) {
        JSONObject loJSON = PurchaseOrderValidator.error(fsMessage);
        loJSON.put("tableRow", fnRow);
        return loJSON;
    }
}
