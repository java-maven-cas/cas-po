package ph.com.guanzongroup.cas.po.ui;

/**
 * The industries' PO screens: the General screens with an industry
 * {@link PurchaseOrderProfile} (integsys had a copy of each screen per industry).
 * cas-app creates a screen from its class, so each profile has a small class
 * per screen; {@link PurchaseOrderScreens} registers them under the industries'
 * integsys menu objects.
 */
public final class PurchaseOrderIndustryScreens {

    private PurchaseOrderIndustryScreens() {
    }

    /** SP Car, SP MC, Monarch Hospitality Entry. */
    public static class EntrySpareParts extends PurchaseOrderGeneral_EntryController {

        public EntrySpareParts() {
            super(PurchaseOrderProfile.SPARE_PARTS);
        }
    }

    /** SP Car, SP MC, Monarch Hospitality Confirmation. */
    public static class ConfirmationSpareParts extends PurchaseOrderGeneral_ConfirmationController {

        public ConfirmationSpareParts() {
            super(PurchaseOrderProfile.SPARE_PARTS);
        }
    }

    /** SP Car, SP MC, Monarch Hospitality Approval. */
    public static class ApprovalSpareParts extends PurchaseOrder_ApprovalController {

        public ApprovalSpareParts() {
            super(PurchaseOrderProfile.SPARE_PARTS);
        }
    }

    /** SP Car, SP MC, Monarch Hospitality History. */
    public static class HistorySpareParts extends PurchaseOrderGeneral_HistoryController {

        public HistorySpareParts() {
            super(PurchaseOrderProfile.SPARE_PARTS);
        }
    }

    /** MC Entry. */
    public static class EntryUnits extends PurchaseOrderGeneral_EntryController {

        public EntryUnits() {
            super(PurchaseOrderProfile.UNITS);
        }
    }

    /** MC Confirmation. */
    public static class ConfirmationUnits extends PurchaseOrderGeneral_ConfirmationController {

        public ConfirmationUnits() {
            super(PurchaseOrderProfile.UNITS);
        }
    }

    /** MC Approval. */
    public static class ApprovalUnits extends PurchaseOrder_ApprovalController {

        public ApprovalUnits() {
            super(PurchaseOrderProfile.UNITS);
        }
    }

    /** MC History. */
    public static class HistoryUnits extends PurchaseOrderGeneral_HistoryController {

        public HistoryUnits() {
            super(PurchaseOrderProfile.UNITS);
        }
    }

    /** Car Entry. */
    public static class EntryUnitsPreOwned extends PurchaseOrderGeneral_EntryController {

        public EntryUnitsPreOwned() {
            super(PurchaseOrderProfile.UNITS_PRE_OWNED);
        }
    }

    /** Car Confirmation. */
    public static class ConfirmationUnitsPreOwned extends PurchaseOrderGeneral_ConfirmationController {

        public ConfirmationUnitsPreOwned() {
            super(PurchaseOrderProfile.UNITS_PRE_OWNED);
        }
    }

    /** Car Approval. */
    public static class ApprovalUnitsPreOwned extends PurchaseOrder_ApprovalController {

        public ApprovalUnitsPreOwned() {
            super(PurchaseOrderProfile.UNITS_PRE_OWNED);
        }
    }

    /** Car History. */
    public static class HistoryUnitsPreOwned extends PurchaseOrderGeneral_HistoryController {

        public HistoryUnitsPreOwned() {
            super(PurchaseOrderProfile.UNITS_PRE_OWNED);
        }
    }

    /** MP, Appliances Entry. */
    public static class EntryUnitsBarcode extends PurchaseOrderGeneral_EntryController {

        public EntryUnitsBarcode() {
            super(PurchaseOrderProfile.UNITS_BARCODE);
        }
    }

    /** MP, Appliances Confirmation. */
    public static class ConfirmationUnitsBarcode extends PurchaseOrderGeneral_ConfirmationController {

        public ConfirmationUnitsBarcode() {
            super(PurchaseOrderProfile.UNITS_BARCODE);
        }
    }

    /** MP, Appliances Approval. */
    public static class ApprovalUnitsBarcode extends PurchaseOrder_ApprovalController {

        public ApprovalUnitsBarcode() {
            super(PurchaseOrderProfile.UNITS_BARCODE);
        }
    }

    /** MP, Appliances History. */
    public static class HistoryUnitsBarcode extends PurchaseOrderGeneral_HistoryController {

        public HistoryUnitsBarcode() {
            super(PurchaseOrderProfile.UNITS_BARCODE);
        }
    }

    /** LP, Monarch Food Entry. */
    public static class EntryFood extends PurchaseOrderGeneral_EntryController {

        public EntryFood() {
            super(PurchaseOrderProfile.FOOD);
        }
    }

    /** LP, Monarch Food Confirmation. */
    public static class ConfirmationFood extends PurchaseOrderGeneral_ConfirmationController {

        public ConfirmationFood() {
            super(PurchaseOrderProfile.FOOD);
        }
    }

    /** LP, Monarch Food Approval. */
    public static class ApprovalFood extends PurchaseOrder_ApprovalController {

        public ApprovalFood() {
            super(PurchaseOrderProfile.FOOD);
        }
    }

    /** LP, Monarch Food History. */
    public static class HistoryFood extends PurchaseOrderGeneral_HistoryController {

        public HistoryFood() {
            super(PurchaseOrderProfile.FOOD);
        }
    }
}
