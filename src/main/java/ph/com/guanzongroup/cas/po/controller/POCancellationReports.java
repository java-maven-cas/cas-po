package ph.com.guanzongroup.cas.po.controller;

import static ph.com.guanzongroup.cas.po.controller.POCancellationReportLayout.text;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperPrint;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.cas.po.controller.POCancellationReportLayout.Column;
import ph.com.guanzongroup.cas.po.status.POCancellationStatus;

/**
 * WI-0024 slice 4 (rules section 8; PC-BR-031, PC-FR-019): the PO
 * cancellation reports.
 * <ul>
 * <li>Register: one row per cancellation of the period, every status.</li>
 * <li>Cancelled lines: the lines of Confirmed cancellations.</li>
 * <li>Summary by PO, supplier, branch, industry or category: the cancelled
 * quantity and amount of Confirmed cancellations.</li>
 * </ul>
 *
 * <p>
 * The amount is quantity times the PO line's price as saved on the
 * cancellation line (no VAT or discount is applied). The date range is on the
 * cancellation date. The access scope is the report screen's, as the
 * quotation reports: an exact industry, category and branch when the menu is
 * not the main or general industry.</p>
 */
public final class POCancellationReports {

    private POCancellationReports() {
    }

    /** How the summary groups the cancelled lines. */
    public enum GroupBy {
        PO("PO No", "b.sOrderNox"),
        SUPPLIER("Supplier", "IFNULL(c.sCompnyNm, '')"),
        BRANCH("Branch", "IFNULL(g.sBranchNm, '')"),
        INDUSTRY("Industry", "IFNULL(d.sDescript, '')"),
        CATEGORY("Category", "IFNULL(j.sDescript, '')");

        final String heading;
        final String column;

        GroupBy(String fsHeading, String fsColumn) {
            heading = fsHeading;
            column = fsColumn;
        }

        public String getHeading() {
            return heading;
        }
    }

    /** The report screen's filters; an empty value: any. */
    public static final class Filter {

        final String dateFrom;
        final String dateTo;
        String industryCode = "";
        String categoryCode = "";
        String branchCode = "";
        String industry = "";
        String category = "";
        String branch = "";
        String supplier = "";
        String orderNo = "";

        /**
         * @param fsDateFrom yyyy-MM-dd
         * @param fsDateTo yyyy-MM-dd
         */
        public Filter(String fsDateFrom, String fsDateTo) {
            dateFrom = fsDateFrom;
            dateTo = fsDateTo;
        }

        /** The menu's industry and category and the user's branch (exact codes). */
        public Filter scope(String fsIndustryCode, String fsCategoryCode, String fsBranchCode) {
            industryCode = nvl(fsIndustryCode);
            categoryCode = nvl(fsCategoryCode);
            branchCode = nvl(fsBranchCode);
            return this;
        }

        /** Name filters (contains); used when the screen is not scoped. */
        public Filter names(String fsIndustry, String fsCategory, String fsBranch) {
            industry = nvl(fsIndustry);
            category = nvl(fsCategory);
            branch = nvl(fsBranch);
            return this;
        }

        public Filter supplier(String fsSupplier) {
            supplier = nvl(fsSupplier);
            return this;
        }

        /** PO number (contains). */
        public Filter orderNo(String fsOrderNo) {
            orderNo = nvl(fsOrderNo);
            return this;
        }

        String condition() {
            return "a.dTransact BETWEEN " + SQLUtil.toSQL(dateFrom) + " AND " + SQLUtil.toSQL(dateTo)
                    + equal("a.sIndstCdx", industryCode)
                    + equal("a.sCategrCd", categoryCode)
                    + equal("a.sBranchCd", branchCode)
                    + like("d.sDescript", industry)
                    + like("j.sDescript", category)
                    + like("g.sBranchNm", branch)
                    + like("c.sCompnyNm", supplier)
                    + like("a.sSourceNo", orderNo);
        }

        private static String equal(String fsColumn, String fsValue) {
            return fsValue == null || fsValue.trim().isEmpty()
                    ? "" : " AND " + fsColumn + " = " + SQLUtil.toSQL(fsValue.trim());
        }

        private static String like(String fsColumn, String fsValue) {
            return fsValue == null || fsValue.trim().isEmpty()
                    ? "" : " AND " + fsColumn + " LIKE " + SQLUtil.toSQL("%" + fsValue.trim() + "%");
        }
    }

    // =====================================================================
    // Rows (bean properties are the report columns)
    // =====================================================================
    /** One cancellation. */
    public static final class RegisterLine {

        String transactionNo = "";
        Date transactionDate;
        String orderNo = "";
        String branch = "";
        String industry = "";
        String category = "";
        String supplier = "";
        int lines;
        double total;
        String status = "";
        String remarks = "";

        public String getTransactionNo() {
            return transactionNo;
        }

        public String getTransactionDate() {
            return POCancellationReportLayout.date(transactionDate);
        }

        public String getOrderNo() {
            return orderNo;
        }

        public String getBranch() {
            return branch;
        }

        public String getIndustry() {
            return industry;
        }

        public String getCategory() {
            return category;
        }

        public String getSupplier() {
            return supplier;
        }

        public Integer getLines() {
            return lines;
        }

        public Double getTotal() {
            return total;
        }

        public String getStatus() {
            return status;
        }

        public String getRemarks() {
            return remarks;
        }
    }

    /** One cancelled line. */
    public static final class CancelledLine {

        String transactionNo = "";
        Date transactionDate;
        String orderNo = "";
        String branch = "";
        String supplier = "";
        String barcode = "";
        String item = "";
        double quantity;
        double unitPrice;

        public String getTransactionNo() {
            return transactionNo;
        }

        public String getTransactionDate() {
            return POCancellationReportLayout.date(transactionDate);
        }

        public String getOrderNo() {
            return orderNo;
        }

        public String getBranch() {
            return branch;
        }

        public String getSupplier() {
            return supplier;
        }

        public String getBarcode() {
            return barcode;
        }

        public String getItem() {
            return item;
        }

        public Double getQuantity() {
            return quantity;
        }

        public Double getUnitPrice() {
            return unitPrice;
        }

        public Double getAmount() {
            return quantity * unitPrice;
        }
    }

    /** One group of the summary. */
    public static final class SummaryLine {

        String group = "";
        int cancellations;
        double quantity;
        double amount;

        public String getGroup() {
            return group;
        }

        public Integer getCancellations() {
            return cancellations;
        }

        public Double getQuantity() {
            return quantity;
        }

        public Double getAmount() {
            return amount;
        }
    }

    // =====================================================================
    // SQL
    // =====================================================================
    private static final String JOINS
            = " LEFT JOIN Client_Master c ON c.sClientID = a.sSupplier"
            + " LEFT JOIN Industry d ON d.sIndstCdx = a.sIndstCdx"
            + " LEFT JOIN Category j ON j.sCategrCd = a.sCategrCd"
            + " LEFT JOIN Branch g ON g.sBranchCd = a.sBranchCd";

    static String registerSQL(Filter foFilter) {
        return "SELECT a.sTransNox, a.dTransact, a.sSourceNo, a.nEntryNox, a.nTranTotl, a.cTranStat, a.sRemarksx,"
                + " IFNULL(c.sCompnyNm, '') xSupplier, IFNULL(d.sDescript, '') xIndustry,"
                + " IFNULL(j.sDescript, '') xCategory, IFNULL(g.sBranchNm, '') xBranchNm"
                + " FROM PO_Cancellation_Master a" + JOINS
                + " WHERE " + foFilter.condition()
                + " ORDER BY a.dTransact, a.sTransNox";
    }

    /** The lines of Confirmed cancellations. */
    static String linesSQL(Filter foFilter) {
        return "SELECT a.sTransNox, a.dTransact, b.nEntryNox, b.sOrderNox, b.nQuantity, b.nUnitPrce,"
                + " IFNULL(i.sBarCodex, '') xBarCodex, IFNULL(i.sDescript, '') xDescript,"
                + " IFNULL(c.sCompnyNm, '') xSupplier, IFNULL(g.sBranchNm, '') xBranchNm"
                + " FROM PO_Cancellation_Master a"
                + " JOIN PO_Cancellation_Detail b ON b.sTransNox = a.sTransNox"
                + " LEFT JOIN Inventory i ON i.sStockIDx = b.sStockIDx"
                + JOINS
                + " WHERE " + foFilter.condition()
                + " AND a.cTranStat = " + SQLUtil.toSQL(POCancellationStatus.CONFIRMED)
                + " ORDER BY a.dTransact, a.sTransNox, b.nEntryNox";
    }

    /** The cancelled quantity and amount of Confirmed cancellations per group. */
    static String summarySQL(Filter foFilter, GroupBy foGroup) {
        return "SELECT " + foGroup.column + " xGroup, COUNT(DISTINCT a.sTransNox) nCancels,"
                + " SUM(b.nQuantity) nQuantity, SUM(b.nQuantity * b.nUnitPrce) nAmountxx"
                + " FROM PO_Cancellation_Master a"
                + " JOIN PO_Cancellation_Detail b ON b.sTransNox = a.sTransNox"
                + JOINS
                + " WHERE " + foFilter.condition()
                + " AND a.cTranStat = " + SQLUtil.toSQL(POCancellationStatus.CONFIRMED)
                + " GROUP BY " + foGroup.column
                + " ORDER BY " + foGroup.column;
    }

    // =====================================================================
    // Loading
    // =====================================================================
    public static List<RegisterLine> register(GRiderCAS foGRider, Filter foFilter) throws SQLException {
        List<RegisterLine> laRows = new ArrayList<>();
        ResultSet loRS = POCancellationReportLayout.query(foGRider, registerSQL(foFilter));
        try {
            while (loRS.next()) {
                RegisterLine loRow = new RegisterLine();
                loRow.transactionNo = text(loRS.getString("sTransNox"));
                loRow.transactionDate = loRS.getDate("dTransact");
                loRow.orderNo = text(loRS.getString("sSourceNo"));
                loRow.branch = text(loRS.getString("xBranchNm"));
                loRow.industry = text(loRS.getString("xIndustry"));
                loRow.category = text(loRS.getString("xCategory"));
                loRow.supplier = text(loRS.getString("xSupplier"));
                loRow.lines = loRS.getInt("nEntryNox");
                loRow.total = loRS.getDouble("nTranTotl");
                loRow.status = POCancellationPrint.statusName(loRS.getString("cTranStat"));
                loRow.remarks = text(loRS.getString("sRemarksx"));
                laRows.add(loRow);
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laRows;
    }

    public static List<CancelledLine> cancelledLines(GRiderCAS foGRider, Filter foFilter) throws SQLException {
        List<CancelledLine> laRows = new ArrayList<>();
        ResultSet loRS = POCancellationReportLayout.query(foGRider, linesSQL(foFilter));
        try {
            while (loRS.next()) {
                CancelledLine loRow = new CancelledLine();
                loRow.transactionNo = text(loRS.getString("sTransNox"));
                loRow.transactionDate = loRS.getDate("dTransact");
                loRow.orderNo = text(loRS.getString("sOrderNox"));
                loRow.branch = text(loRS.getString("xBranchNm"));
                loRow.supplier = text(loRS.getString("xSupplier"));
                loRow.barcode = text(loRS.getString("xBarCodex"));
                loRow.item = text(loRS.getString("xDescript"));
                loRow.quantity = loRS.getDouble("nQuantity");
                loRow.unitPrice = loRS.getDouble("nUnitPrce");
                laRows.add(loRow);
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laRows;
    }

    public static List<SummaryLine> summary(GRiderCAS foGRider, Filter foFilter, GroupBy foGroup) throws SQLException {
        Map<String, SummaryLine> laRows = new LinkedHashMap<>();
        ResultSet loRS = POCancellationReportLayout.query(foGRider, summarySQL(foFilter, foGroup));
        try {
            while (loRS.next()) {
                SummaryLine loRow = new SummaryLine();
                loRow.group = text(loRS.getString("xGroup"));
                loRow.cancellations = loRS.getInt("nCancels");
                loRow.quantity = loRS.getDouble("nQuantity");
                loRow.amount = loRS.getDouble("nAmountxx");
                laRows.put(loRow.group, loRow);
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return new ArrayList<>(laRows.values());
    }

    /** A total row for the summary (group "Total"). */
    public static SummaryLine total(List<SummaryLine> faRows) {
        SummaryLine loTotal = new SummaryLine();
        loTotal.group = "Total";
        for (SummaryLine loRow : faRows) {
            loTotal.cancellations += loRow.cancellations;
            loTotal.quantity += loRow.quantity;
            loTotal.amount += loRow.amount;
        }
        return loTotal;
    }

    // =====================================================================
    // Layouts
    // =====================================================================
    static final Column[] REGISTER_COLUMNS = {
        new Column("transactionNo", "Cancellation No", 76, String.class),
        new Column("transactionDate", "Date", 52, String.class),
        new Column("orderNo", "PO No", 72, String.class),
        new Column("branch", "Branch", 90, String.class),
        new Column("industry", "Industry", 70, String.class),
        new Column("category", "Category", 70, String.class),
        new Column("supplier", "Supplier", 130, String.class),
        new Column("lines", "Lines", 30, Integer.class),
        new Column("total", "Total", 70, Double.class),
        new Column("status", "Status", 56, String.class),
        new Column("remarks", "Reason", 86, String.class)};

    static final Column[] LINE_COLUMNS = {
        new Column("transactionNo", "Cancellation No", 76, String.class),
        new Column("transactionDate", "Date", 52, String.class),
        new Column("orderNo", "PO No", 72, String.class),
        new Column("branch", "Branch", 90, String.class),
        new Column("supplier", "Supplier", 120, String.class),
        new Column("barcode", "Barcode", 80, String.class),
        new Column("item", "Item", 150, String.class),
        new Column("quantity", "Qty", 46, Double.class),
        new Column("unitPrice", "Unit Price", 56, Double.class),
        new Column("amount", "Amount", 60, Double.class)};

    static Column[] summaryColumns(GroupBy foGroup) {
        return new Column[]{
            new Column("group", foGroup.heading, 330, String.class),
            new Column("cancellations", "Cancellations", 90, Integer.class),
            new Column("quantity", "Cancelled Qty", 90, Double.class),
            new Column("amount", "Cancelled Amount", 110, Double.class)};
    }

    public static JasperPrint fillRegister(String fsCompany, String fsSubtitle, List<RegisterLine> faRows)
            throws JRException {
        return POCancellationReportLayout.fill("PO Cancellation Register", fsCompany, fsSubtitle, REGISTER_COLUMNS, faRows);
    }

    public static JasperPrint fillCancelledLines(String fsCompany, String fsSubtitle, List<CancelledLine> faRows)
            throws JRException {
        return POCancellationReportLayout.fill("PO Cancelled Lines (confirmed)", fsCompany, fsSubtitle, LINE_COLUMNS, faRows);
    }

    /** The summary with its total as the last row. */
    public static JasperPrint fillSummary(String fsCompany, String fsSubtitle, GroupBy foGroup, List<SummaryLine> faRows)
            throws JRException {
        List<SummaryLine> laRows = new ArrayList<>(faRows);
        laRows.add(total(faRows));
        return POCancellationReportLayout.fill("PO Cancellation Summary by " + foGroup.heading + " (confirmed)",
                fsCompany, fsSubtitle, summaryColumns(foGroup), laRows);
    }

    private static String nvl(String fsValue) {
        return fsValue == null ? "" : fsValue;
    }
}
