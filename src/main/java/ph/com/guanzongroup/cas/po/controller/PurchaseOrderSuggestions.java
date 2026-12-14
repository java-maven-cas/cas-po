package ph.com.guanzongroup.cas.po.controller;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.appdriver.constant.RecordStatus;
import ph.com.guanzongroup.cas.clt.controller.AP_Client_Master;
import ph.com.guanzongroup.cas.clt.services.ClientControllers;
import ph.com.guanzongroup.cas.invx.Inventory;
import ph.com.guanzongroup.cas.invx.services.InvControllers;
import ph.com.guanzongroup.cas.param.controller.Branch;
import ph.com.guanzongroup.cas.param.controller.Brand;
import ph.com.guanzongroup.cas.param.controller.Project;
import ph.com.guanzongroup.cas.param.controller.Term;
import ph.com.guanzongroup.cas.param.services.ParamControllers;
import ph.com.guanzongroup.cas.po.model.Model_PO_Master;
import ph.com.guanzongroup.cas.po.utility.Suggestion;

/**
 * Auto-suggest lists for the searchable fields of a Purchase Order.
 *
 * <p>
 * Each list is a plain read of the top {@link #LIMIT} matches. It never opens
 * the lookup dialog and never changes the PO; picking a row is done with the
 * PO's Select... methods (PurchaseOrder.SelectSupplier, ...), which apply the
 * record exactly like the search does.</p>
 *
 * <p>
 * The queries start from the same browse SQL and filters as the lookups in
 * {@link PurchaseOrderSearch} (active records, the PO's supplier, category,
 * industry and the row's brand), so a suggestion is always a record the
 * lookup would also offer. Codes match from the start (fast on the index),
 * names match anywhere in the text.</p>
 */
public class PurchaseOrderSuggestions {

    /** Most rows a list returns. */
    public static final int LIMIT = 15;

    private final PurchaseOrder poPO;
    private final Supplier<GRiderCAS> poGRider;
    private final Supplier<ParamControllers> poParams;
    private final Supplier<InvControllers> poInventory;
    private final Supplier<ClientControllers> poClients;

    public PurchaseOrderSuggestions(PurchaseOrder foPO, Supplier<GRiderCAS> foGRider, Supplier<ParamControllers> foParams,
            Supplier<InvControllers> foInventory, Supplier<ClientControllers> foClients) {
        poPO = foPO;
        poGRider = foGRider;
        poParams = foParams;
        poInventory = foInventory;
        poClients = foClients;
    }

    private Model_PO_Master master() {
        return poPO.Master();
    }

    // =====================================================================
    // Header
    // =====================================================================
    /** Active suppliers by client id (from the start) or name (anywhere). */
    public List<Suggestion> supplier(String fsText) throws SQLException, GuanzonException {
        if (isBlank(fsText)) {
            return Collections.emptyList();
        }
        AP_Client_Master loSupplier = poClients.get().APClientMaster();
        loSupplier.setRecordStatus(RecordStatus.ACTIVE);
        String lsSQL = MiscUtil.addCondition(loSupplier.getSQ_Browse(),
                "(a.sClientID LIKE " + startsWith(fsText) + " OR b.sCompnyNm LIKE " + contains(fsText) + ")");
        return read(lsSQL + " ORDER BY b.sCompnyNm LIMIT " + LIMIT, "sClientID", "sClientID", "sCompnyNm", "xAddressx");
    }

    /** Active branches (destination) by code or name. */
    public List<Suggestion> destination(String fsText) throws SQLException, GuanzonException {
        if (isBlank(fsText)) {
            return Collections.emptyList();
        }
        Branch loBranch = poParams.get().Branch();
        loBranch.setRecordStatus(RecordStatus.ACTIVE);
        String lsSQL = MiscUtil.addCondition(loBranch.getSQ_Browse(),
                "(sBranchCd LIKE " + startsWith(fsText) + " OR sBranchNm LIKE " + contains(fsText) + ")");
        return read(lsSQL + " ORDER BY sBranchNm LIMIT " + LIMIT, "sBranchCd", "sBranchCd", "sBranchNm", null);
    }

    /** Active terms by code or description. */
    public List<Suggestion> term(String fsText) throws SQLException, GuanzonException {
        if (isBlank(fsText)) {
            return Collections.emptyList();
        }
        Term loTerm = poParams.get().Term();
        loTerm.setRecordStatus("1");
        String lsSQL = MiscUtil.addCondition(loTerm.getSQ_Browse(),
                "(sTermCode LIKE " + startsWith(fsText) + " OR sDescript LIKE " + contains(fsText) + ")");
        return read(lsSQL + " ORDER BY sDescript LIMIT " + LIMIT, "sTermCode", "sTermCode", "sDescript", null);
    }

    /** Active project titles by code or description (stored as the PO reference). */
    public List<Suggestion> project(String fsText) throws SQLException, GuanzonException {
        if (isBlank(fsText)) {
            return Collections.emptyList();
        }
        Project loProject = poParams.get().Project();
        loProject.setRecordStatus("1");
        String lsSQL = MiscUtil.addCondition(loProject.getSQ_Browse(),
                "(sProjCode LIKE " + startsWith(fsText) + " OR sProjDesc LIKE " + contains(fsText) + ")");
        return read(lsSQL + " ORDER BY sProjDesc LIMIT " + LIMIT, "sProjCode", "sProjCode", "sProjDesc", null);
    }

    // =====================================================================
    // Detail (items of a row)
    // =====================================================================
    /**
     * Active items whose barcode starts with the text.
     *
     * @param fbBySupplier limit to the PO's supplier (as Enter / F3; F4 searches all)
     * @param fbByIndustry limit to the PO's industry (false for General Inventory)
     */
    public List<Suggestion> barcode(String fsText, int fnRow, boolean fbBySupplier, boolean fbByIndustry) throws SQLException, GuanzonException {
        return items(fsText, fnRow, fbBySupplier, fbByIndustry, "a.sBarCodex LIKE " + startsWith(fsText), "a.sBarCodex");
    }

    /** Active items whose description contains the text (same filters as {@link #barcode}). */
    public List<Suggestion> description(String fsText, int fnRow, boolean fbBySupplier, boolean fbByIndustry) throws SQLException, GuanzonException {
        return items(fsText, fnRow, fbBySupplier, fbByIndustry, "a.sDescript LIKE " + contains(fsText), "a.sDescript");
    }

    private List<Suggestion> items(String fsText, int fnRow, boolean fbBySupplier, boolean fbByIndustry,
            String fsMatch, String fsOrder) throws SQLException, GuanzonException {
        if (isBlank(fsText) || fnRow < 0 || fnRow >= poPO.getDetailCount()) {
            return Collections.emptyList();
        }
        Inventory loInventory = poInventory.get().Inventory();
        loInventory.setRecordStatus(RecordStatus.ACTIVE);

        //the same filters as PurchaseOrderSearch.inventory
        String lsSQL = loInventory.getSQ_Browse();
        String lsSupplier = emptyToNull(master().getSupplierID());
        if (fbBySupplier && lsSupplier != null) {
            lsSQL = MiscUtil.addCondition(lsSQL, "g.sSupplier = " + SQLUtil.toSQL(lsSupplier));
        }
        String lsBrand = emptyToNull(poPO.Detail(fnRow).getBrandId());
        if (lsBrand != null) {
            lsSQL = MiscUtil.addCondition(lsSQL, "a.sBrandIDx = " + SQLUtil.toSQL(lsBrand));
        }
        String lsIndustry = emptyToNull(master().getIndustryID());
        if (fbByIndustry && lsIndustry != null) {
            lsSQL = MiscUtil.addCondition(lsSQL, "a.sIndstCdx = " + SQLUtil.toSQL(lsIndustry));
        }
        String lsCategory = master().getCategoryCode();
        if (lsCategory != null) {
            lsSQL = MiscUtil.addCondition(lsSQL, "a.sCategCd1 = " + SQLUtil.toSQL(lsCategory));
        }
        lsSQL = MiscUtil.addCondition(lsSQL, fsMatch)
                + " GROUP BY a.sStockIDx ORDER BY " + fsOrder + " LIMIT " + LIMIT;

        List<Suggestion> laList = new ArrayList<>();
        ResultSet loRS = poGRider.get().executeQuery(lsSQL);
        try {
            while (loRS != null && loRS.next()) {
                laList.add(new Suggestion(loRS.getString("sStockIDx"), loRS.getString("sBarCodex"),
                        loRS.getString("sDescript"), loRS.getString("xMeasurNm"),
                        join(loRS.getString("xBrandNme"), loRS.getString("xModelNme"))));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laList;
    }

    // =====================================================================
    // Units (MC): brand, model, variant and color of a row (owner 2026-12-10)
    // =====================================================================
    /** {@link #unit}: the model field (name anywhere, model code from the start). */
    public static final int UNIT_MODEL = 1;

    /** Active brands of the PO's industry by id (from the start) or name (anywhere), as SearchBrand. */
    public List<Suggestion> brand(String fsText) throws SQLException, GuanzonException {
        if (isBlank(fsText)) {
            return Collections.emptyList();
        }
        Brand loBrand = poParams.get().Brand();
        loBrand.setRecordStatus(RecordStatus.ACTIVE);
        String lsSQL = MiscUtil.addCondition(loBrand.getSQ_Browse(),
                "(a.sBrandIDx LIKE " + startsWith(fsText) + " OR a.sDescript LIKE " + contains(fsText) + ")");
        String lsIndustry = emptyToNull(master().getIndustryID());
        if (lsIndustry != null) {
            lsSQL = MiscUtil.addCondition(lsSQL, "a.sIndstCdx = " + SQLUtil.toSQL(lsIndustry));
        }
        return read(lsSQL + " ORDER BY a.sDescript LIMIT " + LIMIT, "sBrandIDx", "sBrandIDx", "sDescript", null);
    }

    /**
     * Units of a row typed in the model, variant or color field. Model: the
     * same list as SearchModel (the PO's supplier, the row's brand if any,
     * industry, category, record statuses 1-3). Variant / Color: the same
     * list as SearchVariant / SearchColor (the row's brand is needed).
     *
     * @param fnColumn {@link #UNIT_MODEL}, {@link PurchaseOrderSearch#UNIT_VARIANT} or {@link PurchaseOrderSearch#UNIT_COLOR}
     */
    public List<Suggestion> unit(String fsText, int fnRow, int fnColumn) throws SQLException, GuanzonException {
        if (isBlank(fsText) || fnRow < 0 || fnRow >= poPO.getDetailCount()) {
            return Collections.emptyList();
        }
        Inventory loInventory = poInventory.get().Inventory();
        String lsSQL;
        String lsMatch;
        if (fnColumn == UNIT_MODEL) {
            loInventory.setRecordStatus("123");
            lsSQL = PurchaseOrderSearch.unitQuery(loInventory.getSQ_Browse(), emptyToNull(master().getSupplierID()),
                    emptyToNull(poPO.Detail(fnRow).getBrandId()), emptyToNull(master().getIndustryID()),
                    emptyToNull(master().getCategoryCode()), null, null);
            lsMatch = "(c.sDescript LIKE " + contains(fsText) + " OR c.sModelCde LIKE " + startsWith(fsText) + ")";
        } else {
            lsSQL = poPO.Search().unitBrowse(loInventory, fnRow, true, fnColumn);
            if (lsSQL == null) {
                return Collections.emptyList(); //no brand yet: Enter / F3 says so
            }
            lsMatch = fnColumn == PurchaseOrderSearch.UNIT_COLOR
                    ? "d.sDescript LIKE " + contains(fsText)
                    : "TRIM(CONCAT(IFNULL(f.sDescript, ''), ' ', IFNULL(f.nYearMdlx, ''))) LIKE " + contains(fsText);
        }
        //unitQuery ends with GROUP BY: the match goes into the WHERE before it
        lsSQL = MiscUtil.addCondition(lsSQL.substring(0, lsSQL.lastIndexOf(" GROUP BY ")), lsMatch)
                + " GROUP BY a.sStockIDx ORDER BY xModelNme, xVrntName, xColorNme LIMIT " + LIMIT;

        List<Suggestion> laList = new ArrayList<>();
        ResultSet loRS = poGRider.get().executeQuery(lsSQL);
        try {
            while (loRS != null && loRS.next()) {
                laList.add(new Suggestion(loRS.getString("sStockIDx"), loRS.getString("xModelCde"),
                        join(loRS.getString("xModelNme"), loRS.getString("xVrntName"), loRS.getString("xColorNme")),
                        loRS.getString("xBrandNme")));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laList;
    }

    // =====================================================================
    // Helpers
    // =====================================================================
    private List<Suggestion> read(String fsSQL, String fsId, String fsCode, String fsName, String fsDetail) throws SQLException {
        List<Suggestion> laList = new ArrayList<>();
        ResultSet loRS = poGRider.get().executeQuery(fsSQL);
        try {
            while (loRS != null && loRS.next()) {
                laList.add(new Suggestion(loRS.getString(fsId), loRS.getString(fsCode), loRS.getString(fsName),
                        fsDetail == null ? null : loRS.getString(fsDetail)));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laList;
    }

    /** LIKE 'text%' (quoted; a % or _ typed by the user matches itself). */
    static String startsWith(String fsText) {
        return SQLUtil.toSQL(escapeLike(fsText.trim()) + "%");
    }

    /** LIKE '%text%'. */
    static String contains(String fsText) {
        return SQLUtil.toSQL("%" + escapeLike(fsText.trim()) + "%");
    }

    static String escapeLike(String fsText) {
        return fsText.replace("%", "\\%").replace("_", "\\_");
    }

    /** Non-empty values joined with " / ". */
    static String join(String... faValues) {
        StringBuilder loText = new StringBuilder();
        for (String lsValue : faValues) {
            if (lsValue != null && !lsValue.trim().isEmpty()) {
                if (loText.length() > 0) {
                    loText.append(" / ");
                }
                loText.append(lsValue.trim());
            }
        }
        return loText.toString();
    }

    private static boolean isBlank(String fsText) {
        return fsText == null || fsText.trim().isEmpty();
    }

    private static String emptyToNull(String fsValue) {
        return fsValue == null || fsValue.isEmpty() ? null : fsValue;
    }
}
