package ph.com.guanzongroup.cas.po.controller;

import java.sql.SQLException;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.appdriver.agent.MatrixAuthChecker;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;

/**
 * Records a user's approval in a matrix request.
 * <p>
 * MatrixAuthChecker.authTrans (appdriver-agent) opens a transaction and
 * returns without closing it when the approval is saved or was already given,
 * so the next beginTrans failed with "Guanzon Object Execution Sequence Error"
 * (Quotation - Confirm, 2026-12-26). A transaction it left open is committed on
 * success and rolled back otherwise; a transaction the caller already had is
 * left to the caller. Same helper as cas-poqt's QuotationTransaction.authorize.
 */
public final class MatrixAuth {

    private MatrixAuth() {
    }

    public static JSONObject authorize(GRiderCAS foApp, MatrixAuthChecker foCheck, String fsAuthType, String fsUserID)
            throws SQLException, GuanzonException {
        boolean lbNoTrans = foApp.getGConnection().getConnection().getAutoCommit();
        JSONObject loJSON = foCheck.authTrans(fsAuthType, fsUserID);
        if (lbNoTrans && !foApp.getGConnection().getConnection().getAutoCommit()) {
            if ("success".equalsIgnoreCase((String) loJSON.get("result"))) {
                foApp.commitTrans();
            } else {
                foApp.rollbackTrans();
            }
        }
        return loJSON;
    }
}