package ph.com.guanzongroup.cas.po.controller;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import net.sf.jasperreports.engine.design.JRDesignBand;
import net.sf.jasperreports.engine.design.JRDesignExpression;
import net.sf.jasperreports.engine.design.JRDesignField;
import net.sf.jasperreports.engine.design.JRDesignParameter;
import net.sf.jasperreports.engine.design.JRDesignSection;
import net.sf.jasperreports.engine.design.JRDesignStaticText;
import net.sf.jasperreports.engine.design.JRDesignTextField;
import net.sf.jasperreports.engine.design.JasperDesign;
import net.sf.jasperreports.engine.type.HorizontalTextAlignEnum;
import net.sf.jasperreports.engine.type.OrientationEnum;
import net.sf.jasperreports.engine.type.TextAdjustEnum;
import net.sf.jasperreports.engine.type.WhenNoDataTypeEnum;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;

/**
 * WI-0024 slice 4: the layout helpers of the PO cancellation printout and
 * reports (as the quotation reports of cas-poqt, whose helpers are not
 * public). Layouts are built in code, so no report file has to be deployed.
 */
public final class POCancellationReportLayout {

    private POCancellationReportLayout() {
    }

    /** A report column: bean property, heading, width (points), value type. */
    public static final class Column {

        final String property;
        final String heading;
        final int width;
        final Class<?> type;

        public Column(String fsProperty, String fsHeading, int fnWidth, Class<?> foType) {
            property = fsProperty;
            heading = fsHeading;
            width = fnWidth;
            type = foType;
        }

        public String getProperty() {
            return property;
        }

        public int getWidth() {
            return width;
        }
    }

    /** Fills a tabular landscape A4 report: company, title, filters line, the columns, page numbers. */
    public static JasperPrint fill(String fsTitle, String fsCompany, String fsSubtitle, Column[] faColumns, List<?> faRows)
            throws JRException {
        Map<String, Object> loParams = new HashMap<>();
        loParams.put("sCompanyName", text(fsCompany));
        loParams.put("sTitle", text(fsTitle));
        loParams.put("sSubtitle", text(fsSubtitle));
        return JasperFillManager.fillReport(JasperCompileManager.compileReport(design(faColumns)), loParams,
                new JRBeanCollectionDataSource(faRows));
    }

    static JasperDesign design(Column[] faColumns) throws JRException {
        JasperDesign loDesign = new JasperDesign();
        loDesign.setName("POCancellationReport");
        loDesign.setOrientation(OrientationEnum.LANDSCAPE);
        loDesign.setPageWidth(842);
        loDesign.setPageHeight(595);
        loDesign.setLeftMargin(20);
        loDesign.setRightMargin(20);
        loDesign.setTopMargin(20);
        loDesign.setBottomMargin(20);
        loDesign.setColumnWidth(802);
        for (String lsName : new String[]{"sCompanyName", "sTitle", "sSubtitle"}) {
            loDesign.addParameter(parameter(lsName, String.class));
        }
        for (Column loColumn : faColumns) {
            JRDesignField loField = new JRDesignField();
            loField.setName(loColumn.property);
            loField.setValueClass(loColumn.type);
            loDesign.addField(loField);
        }

        JRDesignBand loTitle = new JRDesignBand();
        loTitle.setHeight(54);
        loTitle.addElement(text("$P{sCompanyName}", 0, 0, 802, 16, 12, true, HorizontalTextAlignEnum.LEFT, null));
        loTitle.addElement(text("$P{sTitle}", 0, 17, 802, 16, 11, true, HorizontalTextAlignEnum.LEFT, null));
        loTitle.addElement(text("$P{sSubtitle}", 0, 34, 802, 14, 8, false, HorizontalTextAlignEnum.LEFT, null));
        loDesign.setTitle(loTitle);

        JRDesignBand loHeader = new JRDesignBand();
        loHeader.setHeight(16);
        JRDesignBand loDetail = new JRDesignBand();
        loDetail.setHeight(14);
        int lnX = 0;
        for (Column loColumn : faColumns) {
            HorizontalTextAlignEnum loAlign = Number.class.isAssignableFrom(loColumn.type)
                    ? HorizontalTextAlignEnum.RIGHT : HorizontalTextAlignEnum.LEFT;
            loHeader.addElement(label(loColumn.heading, lnX, 0, loColumn.width, 16, 8, true, loAlign));
            String lsPattern = Double.class.equals(loColumn.type) ? "#,##0.00" : null;
            loDetail.addElement(text("$F{" + loColumn.property + "}", lnX, 0, loColumn.width, 14, 8, false, loAlign, lsPattern));
            lnX += loColumn.width;
        }
        loDesign.setColumnHeader(loHeader);
        ((JRDesignSection) loDesign.getDetailSection()).addBand(loDetail);

        JRDesignBand loFooter = new JRDesignBand();
        loFooter.setHeight(14);
        loFooter.addElement(text("\"Page \" + $V{PAGE_NUMBER}", 0, 0, 802, 14, 8, false, HorizontalTextAlignEnum.RIGHT, null));
        loDesign.setPageFooter(loFooter);
        loDesign.setWhenNoDataType(WhenNoDataTypeEnum.ALL_SECTIONS_NO_DETAIL);
        return loDesign;
    }

    static JRDesignParameter parameter(String fsName, Class<?> foType) {
        JRDesignParameter loParam = new JRDesignParameter();
        loParam.setName(fsName);
        loParam.setValueClass(foType);
        return loParam;
    }

    static JRDesignStaticText label(String fsText, int fnX, int fnY, int fnWidth, int fnHeight, float fnFont,
            boolean fbBold, HorizontalTextAlignEnum foAlign) {
        JRDesignStaticText loLabel = new JRDesignStaticText();
        loLabel.setX(fnX);
        loLabel.setY(fnY);
        loLabel.setWidth(fnWidth);
        loLabel.setHeight(fnHeight);
        loLabel.setText(fsText);
        loLabel.setFontSize(fnFont);
        loLabel.setBold(fbBold);
        loLabel.setHorizontalTextAlign(foAlign);
        return loLabel;
    }

    static JRDesignTextField text(String fsExpression, int fnX, int fnY, int fnWidth, int fnHeight,
            float fnFont, boolean fbBold, HorizontalTextAlignEnum foAlign, String fsPattern) {
        JRDesignTextField loText = new JRDesignTextField();
        loText.setX(fnX);
        loText.setY(fnY);
        loText.setWidth(fnWidth);
        loText.setHeight(fnHeight);
        loText.setExpression(new JRDesignExpression(fsExpression));
        loText.setFontSize(fnFont);
        loText.setBold(fbBold);
        loText.setHorizontalTextAlign(foAlign);
        loText.setTextAdjust(TextAdjustEnum.CUT_TEXT);
        loText.setBlankWhenNull(true);
        if (fsPattern != null) {
            loText.setPattern(fsPattern);
        }
        return loText;
    }

    // =====================================================================
    static ResultSet query(GRiderCAS foGRider, String fsSQL) throws SQLException {
        ResultSet loRS = foGRider.executeQuery(fsSQL);
        if (loRS == null) {
            throw new SQLException("Unable to load the report.");
        }
        return loRS;
    }

    /** MM/dd/yyyy; blank for no date or the database's "no date" (1900-01-01 and before). */
    public static String date(Date fdValue) {
        Date ldValue = realDate(fdValue);
        return ldValue == null ? "" : new SimpleDateFormat("MM/dd/yyyy").format(ldValue);
    }

    static String dateTime(Date fdValue) {
        Date ldValue = realDate(fdValue);
        return ldValue == null ? "" : new SimpleDateFormat("MM/dd/yyyy hh:mm a", Locale.ENGLISH).format(ldValue);
    }

    static Date realDate(Date fdValue) {
        if (fdValue == null) {
            return null;
        }
        return new SimpleDateFormat("yyyy").format(fdValue).compareTo("1900") <= 0 ? null : fdValue;
    }

    /** A user's name; the stored user is encrypted when longer than a user ID (as the quotation printout reads it). */
    static String userName(GRiderCAS foGRider, String fsStored) throws SQLException {
        String lsStored = text(fsStored);
        if (lsStored.isEmpty()) {
            return "";
        }
        String lsUserId = text(lsStored.length() > 10 ? foGRider.Decrypt(lsStored) : lsStored);
        ResultSet loRS = query(foGRider, userSQL(lsUserId));
        try {
            return loRS.next() ? text(loRS.getString("sCompnyNm")) : "";
        } finally {
            MiscUtil.close(loRS);
        }
    }

    /** A user's name (as the quotation printout reads it). */
    static String userSQL(String fsUserId) {
        return "SELECT b.sCompnyNm FROM xxxSysUser a"
                + " LEFT JOIN Client_Master b ON b.sClientID = a.sEmployNo"
                + " WHERE a.sUserIDxx = " + ph.com.guanzongroup.appdriver.base.SQLUtil.toSQL(fsUserId);
    }

    static String text(String fsValue) {
        return fsValue == null ? "" : fsValue.trim();
    }
}
