package ph.com.guanzongroup.cas.po.controller;

import static ph.com.guanzongroup.cas.po.controller.POCancellationReportLayout.label;
import static ph.com.guanzongroup.cas.po.controller.POCancellationReportLayout.parameter;
import static ph.com.guanzongroup.cas.po.controller.POCancellationReportLayout.text;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import net.sf.jasperreports.engine.design.JRDesignBand;
import net.sf.jasperreports.engine.design.JRDesignField;
import net.sf.jasperreports.engine.design.JRDesignSection;
import net.sf.jasperreports.engine.design.JasperDesign;
import net.sf.jasperreports.engine.type.HorizontalTextAlignEnum;
import net.sf.jasperreports.engine.type.WhenNoDataTypeEnum;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.cas.po.status.POCancellationStatus;

/**
 * WI-0024 slice 4 (rules section 8; PC-BR-030, PC-FR-018): the PO
 * cancellation printout.
 *
 * <p>
 * Shows the header (cancellation and PO numbers, supplier, branch, industry,
 * category, status, reason), the lines with their quantity, the PO line's
 * price and the amount, and the total as saved (nothing is recomputed).
 * Below them the encoder with the date and time it was entered, and the
 * confirmer with the date and time from the status history (the latest
 * active change to Confirmed). A step not yet done prints blank.</p>
 */
public final class POCancellationPrint {

    static final String TABLE = "PO_Cancellation_Master";

    /** One printed line. */
    public static final class Line {

        int entryNo;
        String orderNo = "";
        String barcode = "";
        String item = "";
        double quantity;
        double unitPrice;

        public Integer getEntryNo() {
            return entryNo;
        }

        public String getOrderNo() {
            return orderNo;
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

    /** A signatory: name and when; both empty when the step is not done. */
    public static final class Signatory {

        final String name;
        final String when;

        Signatory(String fsName, String fsWhen) {
            name = fsName == null ? "" : fsName;
            when = fsWhen == null ? "" : fsWhen;
        }

        public String getName() {
            return name;
        }

        public String getWhen() {
            return when;
        }
    }

    private final Map<String, Object> paHeader = new HashMap<>();
    private final List<Line> paLines = new ArrayList<>();
    private Signatory poEncoder = new Signatory("", "");
    private Signatory poConfirmer = new Signatory("", "");

    private POCancellationPrint() {
    }

    static String masterSQL(String fsTransNo) {
        return "SELECT a.sTransNox, a.dTransact, a.sSourceNo, a.sRemarksx, a.cTranStat, a.nTranTotl, a.sEntryByx, a.dEntryDte,"
                + " IFNULL(c.sCompnyNm, '') xSupplier, IFNULL(g.sBranchNm, '') xBranchNm, IFNULL(d.sDescript, '') xIndustry,"
                + " IFNULL(j.sDescript, '') xCategory, IFNULL(o.sCompnyNm, '') xCompany"
                + " FROM PO_Cancellation_Master a"
                + " LEFT JOIN Client_Master c ON c.sClientID = a.sSupplier"
                + " LEFT JOIN Branch g ON g.sBranchCd = a.sBranchCd"
                + " LEFT JOIN Industry d ON d.sIndstCdx = a.sIndstCdx"
                + " LEFT JOIN Category j ON j.sCategrCd = a.sCategrCd"
                + " LEFT JOIN Company o ON o.sCompnyID = a.sCompnyID"
                + " WHERE a.sTransNox = " + SQLUtil.toSQL(fsTransNo);
    }

    static String linesSQL(String fsTransNo) {
        return "SELECT b.nEntryNox, b.sOrderNox, b.sStockIDx, b.nQuantity, b.nUnitPrce,"
                + " IFNULL(i.sBarCodex, '') xBarCodex, IFNULL(i.sDescript, '') xDescript"
                + " FROM PO_Cancellation_Detail b"
                + " LEFT JOIN Inventory i ON i.sStockIDx = b.sStockIDx"
                + " WHERE b.sTransNox = " + SQLUtil.toSQL(fsTransNo)
                + " ORDER BY b.nEntryNox";
    }

    /** The latest active change of the cancellation to the status (the user who made it, and when). */
    static String historySQL(String fsTransNo, String fsStatus) {
        return "SELECT sModified, dModified FROM Transaction_Status_History"
                + " WHERE sTableNme = " + SQLUtil.toSQL(TABLE)
                + " AND sSourceNo = " + SQLUtil.toSQL(fsTransNo)
                + " AND cRefrStat = " + SQLUtil.toSQL(fsStatus)
                + " AND cTranStat = '1'"
                + " ORDER BY dModified DESC LIMIT 1";
    }

    /** Confirmed, and Cancelled (a cancellation is reversed only from Confirmed). */
    static boolean isConfirmed(String fsStatus) {
        return POCancellationStatus.CONFIRMED.equals(fsStatus) || POCancellationStatus.CANCELLED.equals(fsStatus);
    }

    /** The status name in normal case ("Confirmed"); the code itself when unknown. */
    public static String statusName(String fsStatus) {
        try {
            String lsName = POCancellationStatus.STATUS.get(Integer.parseInt(text(fsStatus)));
            return lsName.charAt(0) + lsName.substring(1).toLowerCase();
        } catch (RuntimeException ex) {
            return text(fsStatus);
        }
    }

    /** Loads a cancellation for printing. */
    public static POCancellationPrint load(GRiderCAS foGRider, String fsTransNo) throws SQLException {
        POCancellationPrint loPrint = new POCancellationPrint();
        String lsStatus;
        ResultSet loRS = POCancellationReportLayout.query(foGRider, masterSQL(fsTransNo));
        try {
            if (!loRS.next()) {
                throw new SQLException("PO cancellation " + fsTransNo + " was not found.");
            }
            Map<String, Object> laHeader = loPrint.paHeader;
            laHeader.put("sCompanyName", text(loRS.getString("xCompany")));
            laHeader.put("sTransNox", text(loRS.getString("sTransNox")));
            laHeader.put("sTransact", POCancellationReportLayout.date(loRS.getDate("dTransact")));
            laHeader.put("sOrderNo", text(loRS.getString("sSourceNo")));
            laHeader.put("sSupplier", text(loRS.getString("xSupplier")));
            laHeader.put("sBranch", text(loRS.getString("xBranchNm")));
            laHeader.put("sIndustry", text(loRS.getString("xIndustry")));
            laHeader.put("sCategory", text(loRS.getString("xCategory")));
            lsStatus = text(loRS.getString("cTranStat"));
            laHeader.put("sStatus", statusName(lsStatus));
            laHeader.put("sRemarks", text(loRS.getString("sRemarksx")));
            laHeader.put("nTranTotl", loRS.getDouble("nTranTotl"));
            loPrint.poEncoder = new Signatory(POCancellationReportLayout.userName(foGRider, loRS.getString("sEntryByx")),
                    POCancellationReportLayout.dateTime(loRS.getTimestamp("dEntryDte")));
        } finally {
            MiscUtil.close(loRS);
        }

        loRS = POCancellationReportLayout.query(foGRider, linesSQL(fsTransNo));
        try {
            while (loRS.next()) {
                Line loLine = new Line();
                loLine.entryNo = loRS.getInt("nEntryNox");
                loLine.orderNo = text(loRS.getString("sOrderNox"));
                loLine.barcode = text(loRS.getString("xBarCodex"));
                loLine.item = text(loRS.getString("xDescript"));
                loLine.quantity = loRS.getDouble("nQuantity");
                loLine.unitPrice = loRS.getDouble("nUnitPrce");
                loPrint.paLines.add(loLine);
            }
        } finally {
            MiscUtil.close(loRS);
        }

        if (isConfirmed(lsStatus)) {
            loRS = POCancellationReportLayout.query(foGRider, historySQL(fsTransNo, POCancellationStatus.CONFIRMED));
            try {
                if (loRS.next()) {
                    String lsName = POCancellationReportLayout.userName(foGRider, loRS.getString("sModified"));
                    loPrint.poConfirmer = new Signatory(lsName,
                            lsName.isEmpty() ? "" : POCancellationReportLayout.dateTime(loRS.getTimestamp("dModified")));
                }
            } finally {
                MiscUtil.close(loRS);
            }
        }
        return loPrint;
    }

    public List<Line> getLines() {
        return new ArrayList<>(paLines);
    }

    public Object getHeader(String fsKey) {
        return paHeader.get(fsKey);
    }

    public Signatory getEncoder() {
        return poEncoder;
    }

    public Signatory getConfirmer() {
        return poConfirmer;
    }

    // =====================================================================
    // Layout (portrait A4)
    // =====================================================================
    static final String[] TEXT_PARAMS = {"sCompanyName", "sTransNox", "sTransact", "sOrderNo", "sSupplier", "sBranch",
        "sIndustry", "sCategory", "sStatus", "sRemarks", "sEncoder", "sEncoded", "sConfirmer", "sConfirmed"};

    public JasperPrint fill() throws JRException {
        Map<String, Object> loParams = new HashMap<>(paHeader);
        loParams.put("sEncoder", poEncoder.name);
        loParams.put("sEncoded", poEncoder.when);
        loParams.put("sConfirmer", poConfirmer.name);
        loParams.put("sConfirmed", poConfirmer.when);
        return JasperFillManager.fillReport(JasperCompileManager.compileReport(design()), loParams,
                new JRBeanCollectionDataSource(paLines));
    }

    static JasperDesign design() throws JRException {
        JasperDesign loDesign = new JasperDesign();
        loDesign.setName("POCancellation");
        loDesign.setPageWidth(595);
        loDesign.setPageHeight(842);
        loDesign.setLeftMargin(30);
        loDesign.setRightMargin(30);
        loDesign.setTopMargin(30);
        loDesign.setBottomMargin(30);
        loDesign.setColumnWidth(535);
        for (String lsName : TEXT_PARAMS) {
            loDesign.addParameter(parameter(lsName, String.class));
        }
        loDesign.addParameter(parameter("nTranTotl", Double.class));
        String[][] laFields = {{"entryNo", "java.lang.Integer"}, {"orderNo", "java.lang.String"},
            {"barcode", "java.lang.String"}, {"item", "java.lang.String"}, {"quantity", "java.lang.Double"},
            {"unitPrice", "java.lang.Double"}, {"amount", "java.lang.Double"}};
        for (String[] laField : laFields) {
            JRDesignField loField = new JRDesignField();
            loField.setName(laField[0]);
            loField.setValueClassName(laField[1]);
            loDesign.addField(loField);
        }

        JRDesignBand loTitle = new JRDesignBand();
        loTitle.setHeight(136);
        loTitle.addElement(text("$P{sCompanyName}", 0, 0, 535, 16, 12, true, HorizontalTextAlignEnum.CENTER, null));
        loTitle.addElement(label("PURCHASE ORDER CANCELLATION", 0, 18, 535, 16, 11, true, HorizontalTextAlignEnum.CENTER));
        String[][] laLeft = {{"Cancellation No", "$P{sTransNox}"}, {"Date", "$P{sTransact}"}, {"PO No", "$P{sOrderNo}"},
            {"Supplier", "$P{sSupplier}"}, {"Branch", "$P{sBranch}"}};
        String[][] laRight = {{"Industry", "$P{sIndustry}"}, {"Category", "$P{sCategory}"}, {"Status", "$P{sStatus}"}};
        for (int lnRow = 0; lnRow < laLeft.length; lnRow++) {
            int lnY = 42 + lnRow * 14;
            loTitle.addElement(label(laLeft[lnRow][0], 0, lnY, 85, 14, 9, true, HorizontalTextAlignEnum.LEFT));
            loTitle.addElement(text(laLeft[lnRow][1], 85, lnY, 200, 14, 9, false, HorizontalTextAlignEnum.LEFT, null));
        }
        for (int lnRow = 0; lnRow < laRight.length; lnRow++) {
            int lnY = 42 + lnRow * 14;
            loTitle.addElement(label(laRight[lnRow][0], 300, lnY, 70, 14, 9, true, HorizontalTextAlignEnum.LEFT));
            loTitle.addElement(text(laRight[lnRow][1], 370, lnY, 165, 14, 9, false, HorizontalTextAlignEnum.LEFT, null));
        }
        loTitle.addElement(label("Reason", 0, 114, 85, 14, 9, true, HorizontalTextAlignEnum.LEFT));
        loTitle.addElement(text("$P{sRemarks}", 85, 114, 450, 14, 9, false, HorizontalTextAlignEnum.LEFT, null));
        loDesign.setTitle(loTitle);

        Object[][] laColumns = {{"entryNo", "No", 24, null}, {"orderNo", "PO No", 72, null},
            {"barcode", "Barcode", 80, null}, {"item", "Item", 174, null},
            {"quantity", "Qty", 45, "#,##0.##"}, {"unitPrice", "Unit Price", 65, "#,##0.00"},
            {"amount", "Amount", 75, "#,##0.00"}};
        JRDesignBand loHeader = new JRDesignBand();
        loHeader.setHeight(16);
        JRDesignBand loDetail = new JRDesignBand();
        loDetail.setHeight(14);
        int lnX = 0;
        for (Object[] laColumn : laColumns) {
            int lnWidth = (Integer) laColumn[2];
            HorizontalTextAlignEnum loAlign = laColumn[3] == null && !"entryNo".equals(laColumn[0])
                    ? HorizontalTextAlignEnum.LEFT : HorizontalTextAlignEnum.RIGHT;
            loHeader.addElement(label((String) laColumn[1], lnX, 0, lnWidth, 16, 8, true, loAlign));
            loDetail.addElement(text("$F{" + laColumn[0] + "}", lnX, 0, lnWidth, 14, 8, false, loAlign,
                    (String) laColumn[3]));
            lnX += lnWidth;
        }
        loDesign.setColumnHeader(loHeader);
        ((JRDesignSection) loDesign.getDetailSection()).addBand(loDetail);

        JRDesignBand loSummary = new JRDesignBand();
        loSummary.setHeight(110);
        loSummary.addElement(label("Total", 335, 6, 120, 13, 9, true, HorizontalTextAlignEnum.LEFT));
        loSummary.addElement(text("$P{nTranTotl}", 455, 6, 80, 13, 9, true, HorizontalTextAlignEnum.RIGHT, "#,##0.00"));
        String[][] laSigners = {{"Encoded by", "$P{sEncoder}", "$P{sEncoded}"},
            {"Confirmed by", "$P{sConfirmer}", "$P{sConfirmed}"}};
        for (int lnCol = 0; lnCol < laSigners.length; lnCol++) {
            int lnSx = lnCol * 270;
            loSummary.addElement(label(laSigners[lnCol][0], lnSx, 36, 240, 14, 8, false, HorizontalTextAlignEnum.LEFT));
            loSummary.addElement(text(laSigners[lnCol][1], lnSx, 62, 240, 14, 9, true, HorizontalTextAlignEnum.CENTER, null));
            loSummary.addElement(label("______________________________________", lnSx, 72, 240, 12, 8, false,
                    HorizontalTextAlignEnum.CENTER));
            loSummary.addElement(text(laSigners[lnCol][2], lnSx, 86, 240, 12, 7, false, HorizontalTextAlignEnum.CENTER, null));
        }
        loDesign.setSummary(loSummary);

        JRDesignBand loFooter = new JRDesignBand();
        loFooter.setHeight(14);
        loFooter.addElement(text("\"Page \" + $V{PAGE_NUMBER}", 0, 0, 535, 14, 7, false, HorizontalTextAlignEnum.RIGHT, null));
        loDesign.setPageFooter(loFooter);
        loDesign.setWhenNoDataType(WhenNoDataTypeEnum.ALL_SECTIONS_NO_DETAIL);
        return loDesign;
    }
}
