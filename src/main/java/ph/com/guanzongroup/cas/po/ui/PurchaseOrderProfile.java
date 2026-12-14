package ph.com.guanzongroup.cas.po.ui;

import ph.com.guanzongroup.cas.po.status.PurchaseOrderStaticData;

/**
 * What differs between the industries' Purchase Order screens. integsys had a
 * copy of each PO screen per industry (PurchaseOrder_EntryMC, _EntryMP, ...),
 * all on the same General controller; the copies differed only in these
 * points. cas-po has one set of screens and registers them under every
 * industry's menu object with the profile below (see {@link PurchaseOrderScreens}).
 */
public enum PurchaseOrderProfile {

    /** integsys PurchaseOrder_Entry / Confirmation / Approval / History. */
    GENERAL(ItemEntry.BARCODE_GENERAL, true, false, false, PurchaseOrderStaticData.Printing_CARSp_MCSp_General),
    /** SP Car, SP MC and Monarch Hospitality: as General without the project lookup. */
    SPARE_PARTS(ItemEntry.BARCODE_GENERAL, false, false, false, PurchaseOrderStaticData.Printing_CARSp_MCSp_General),
    /** MC: items by Brand then Model (no barcode / description, category, measure); variant shown. */
    UNITS(ItemEntry.BRAND_MODEL, false, false, false, PurchaseOrderStaticData.Printing_CAR_MC_MPUnit_Appliance),
    /** Car: as MC, with the PO's Pre-Owned flag. */
    UNITS_PRE_OWNED(ItemEntry.BRAND_MODEL, false, false, true, PurchaseOrderStaticData.Printing_CAR_MC_MPUnit_Appliance),
    /** MP and Appliances: barcode / description (industry items) and Brand / Model; variant shown. */
    UNITS_BARCODE(ItemEntry.BARCODE, false, false, false, PurchaseOrderStaticData.Printing_CAR_MC_MPUnit_Appliance),
    /**
     * LP and Monarch Food: the Pedritos print-out. Whole quantities, like the
     * other industries (owner 2026-12-12: inventory split / merge handles the
     * unit of measure later; integsys allowed decimals here).
     */
    FOOD(ItemEntry.BARCODE_GENERAL, false, false, false, PurchaseOrderStaticData.Printing_Pedritos);

    /** How the user picks the item of a detail line. */
    public enum ItemEntry {
        /** SearchBarcodeGeneral / SearchBarcodeDescriptionGeneral (General Inventory items). */
        BARCODE_GENERAL,
        /** SearchBarcode / SearchBarcodeDescription, plus Brand and Model searches. */
        BARCODE,
        /** SearchBrand, then SearchModel (the model picks the item). */
        BRAND_MODEL
    }

    private final ItemEntry peItemEntry;
    private final boolean pbProjectLookup;
    private final boolean pbDecimalQuantity;
    private final boolean pbPreOwned;
    private final String psPrintType;

    PurchaseOrderProfile(ItemEntry feItemEntry, boolean fbProjectLookup, boolean fbDecimalQuantity,
            boolean fbPreOwned, String fsPrintType) {
        peItemEntry = feItemEntry;
        pbProjectLookup = fbProjectLookup;
        pbDecimalQuantity = fbDecimalQuantity;
        pbPreOwned = fbPreOwned;
        psPrintType = fsPrintType;
    }

    public ItemEntry getItemEntry() {
        return peItemEntry;
    }

    /** Barcode and Description fields are used (not for MC / Car). */
    public boolean hasBarcode() {
        return peItemEntry != ItemEntry.BRAND_MODEL;
    }

    /** Brand and Model are searchable fields (units); otherwise they only show the item's. */
    public boolean searchesBrandModel() {
        return peItemEntry != ItemEntry.BARCODE_GENERAL;
    }

    /** Units show the variant in place of category and measure. */
    public boolean isUnits() {
        return peItemEntry != ItemEntry.BARCODE_GENERAL;
    }

    /** Reference No. searches the projects (General only); elsewhere it is plain text. */
    public boolean hasProjectLookup() {
        return pbProjectLookup;
    }

    /** Order quantities with decimals; no profile uses them now (Food went whole, owner 2026-12-12). */
    public boolean isDecimalQuantity() {
        return pbDecimalQuantity;
    }

    /** The PO's Pre-Owned check box (Car). */
    public boolean hasPreOwned() {
        return pbPreOwned;
    }

    /** PurchaseOrderStaticData print type passed to printTransaction. */
    public String getPrintType() {
        return psPrintType;
    }

    /** Typed quantity as a number (commas removed); 0 when empty or not a number. */
    public double parseQuantity(String fsValue) {
        if (fsValue == null) {
            return 0;
        }
        String lsValue = fsValue.replace(",", "").trim();
        if (lsValue.isEmpty()) {
            return 0;
        }
        try {
            double lnValue = Double.parseDouble(lsValue);
            return pbDecimalQuantity ? lnValue : Math.floor(lnValue);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    /** Quantity as the order quantity field shows it ("12" or "12.50"). */
    public String formatQuantity(double fnValue) {
        return pbDecimalQuantity ? String.format("%,.2f", fnValue) : String.valueOf((long) fnValue);
    }
}
