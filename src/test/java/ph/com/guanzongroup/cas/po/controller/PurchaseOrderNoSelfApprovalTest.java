package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.po.controller.TestKit.err;
import static ph.com.guanzongroup.cas.po.controller.TestKit.json;
import static ph.com.guanzongroup.cas.po.controller.TestKit.ok;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashSet;
import ph.com.guanzongroup.appdriver.agent.ActionAuthManager;
import ph.com.guanzongroup.appdriver.agent.MatrixAuthChecker;
import ph.com.guanzongroup.appdriver.constant.EditMode;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedConstruction;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;

/**
 * WI-0020 Phase A2 (APR-0009, PO-ISS-12): when an industry does not allow
 * self-approval (Motorcycle), the user who prepared or confirmed the PO cannot
 * be the one who approves it. The current user (U001) is the default
 * approver; M001 is the approving officer who signs in.
 */
public class PurchaseOrderNoSelfApprovalTest extends ControllerTestBase {

    private static final String SELF_MESSAGE = "cannot approve it";

    /** The PO under test, with self-approval blocked as in PurchaseOrderMC. */
    @Before
    public void blockSelfApproval() {
        po = new TestGeneralPO() {
            @Override
            protected boolean isSelfApprovalAllowed() {
                return false;
            }
        };
        po.wire(gr, master);
        po.setUserPrompt(prompt);
        po.mode(EditMode.READY);
        po.parent(false);
        stub = po.stub;
    }

    private void preparedOrConfirmedBy(String... faUserIds) throws Exception {
        when(stub.audit.getPreparerAndConfirmerIds("PO_Master", TRANS_NO))
                .thenReturn(new HashSet<>(Arrays.asList(faUserIds)));
    }

    private JSONObject approve() throws Exception {
        return po.authorizeStatus(PurchaseOrderStatus.APPROVED, "Approval matrix", "Approve Transaction",
                new MatrixAuthChecker[1]);
    }

    private static String result(JSONObject foJSON) {
        return (String) foJSON.get("result");
    }

    /** User rights: the current user and officer M001 (level 4) are both authorized. */
    private static MockedConstruction<ActionAuthManager> bothAuthorized() {
        return org.mockito.Mockito.mockConstruction(ActionAuthManager.class, (m, c) -> {
            when(m.isAuthorized()).thenReturn(json("result", "true"));
            when(m.isAuthorized("M001", 4)).thenReturn(json("result", "true"));
        });
    }

    private void officerSignsIn(String fsUserId) throws Exception {
        when(prompt.getUserApproval(gr)).thenReturn(json("result", "success", "sUserIDxx", fsUserId, "nUserLevl", "4"));
    }

    @SuppressWarnings("unchecked")
    private void withMatrix() throws Exception {
        JSONArray laMatrix = new JSONArray();
        laMatrix.add(json("sAuthType", "PO1"));
        JSONObject loJSON = ok();
        loJSON.put("matrix", laMatrix);
        when(stub.validator.validate()).thenReturn(loJSON);
        matrixAuthorizedBy(); //nobody yet
    }

    /** Users who authorized the matrix request (Transaction_Authorization_Recipient). */
    @SuppressWarnings("unchecked")
    private void matrixAuthorizedBy(String... faUserIds) throws Exception {
        java.util.Map<String, Object>[] laRows = new java.util.Map[faUserIds.length];
        for (int lnCtr = 0; lnCtr < faUserIds.length; lnCtr++) {
            laRows[lnCtr] = TestKit.row("sUserIDxx", faUserIds[lnCtr]);
        }
        when(gr.executeQuery(contains("Transaction_Authorization_Recipient"))).thenReturn(TestKit.rows(laRows));
    }

    /** A matrix already authorized in full (e.g. from the mobile app). */
    private static MockedConstruction<MatrixAuthChecker> matrixAuthorized() {
        return org.mockito.Mockito.mockConstruction(MatrixAuthChecker.class, (m, c) -> {
            when(m.loadAuth()).thenReturn(ok());
            when(m.isAuthOkay()).thenReturn(true);
        });
    }

    // =====================================================================
    // Matrix authorized outside this screen (PO user test MC-19)
    // =====================================================================
    @Test
    public void matrix_authorizedByThePreparer_isRefused() throws Exception {
        withMatrix();
        preparedOrConfirmedBy("P001", "C001");
        matrixAuthorizedBy("A001", "P001");
        try (MockedConstruction<MatrixAuthChecker> loMatrix = matrixAuthorized()) {
            JSONObject loJSON = approve();
            assertEquals("error", result(loJSON));
            assertTrue(String.valueOf(loJSON.get("message")).contains(SELF_MESSAGE));
        }
    }

    @Test
    public void matrix_authorizedByOthers_isAccepted() throws Exception {
        withMatrix();
        preparedOrConfirmedBy("P001", "C001");
        matrixAuthorizedBy("A001", "A002");
        try (MockedConstruction<MatrixAuthChecker> loMatrix = matrixAuthorized()) {
            assertEquals("success", result(approve()));
        }
    }

    @Test
    public void matrix_authorizerLookupFailure_stopsTheApproval() throws Exception {
        withMatrix();
        preparedOrConfirmedBy("P001");
        when(gr.executeQuery(contains("Transaction_Authorization_Recipient"))).thenReturn(null);
        try (MockedConstruction<MatrixAuthChecker> loMatrix = matrixAuthorized()) {
            assertEquals("error", result(approve()));
        }
    }

    @Test
    public void matrix_authorizersAreNotChecked_whenSelfApprovalIsAllowed() throws Exception {
        TestGeneralPO loGeneral = new TestGeneralPO();
        loGeneral.wire(gr, master);
        loGeneral.setUserPrompt(prompt);
        loGeneral.mode(EditMode.READY);
        loGeneral.parent(false);
        JSONArray laMatrix = new JSONArray();
        laMatrix.add(json("sAuthType", "PO1"));
        JSONObject loValid = ok();
        loValid.put("matrix", laMatrix);
        when(loGeneral.stub.validator.validate()).thenReturn(loValid);
        try (MockedConstruction<MatrixAuthChecker> loMatrix = matrixAuthorized()) {
            assertEquals("success", result(loGeneral.authorizeStatus(PurchaseOrderStatus.APPROVED, "", "Approve",
                    new MatrixAuthChecker[1])));
            verify(gr, never()).executeQuery(contains("Transaction_Authorization_Recipient"));
        }
    }

    // =====================================================================
    // User rights path (no authorization matrix)
    // =====================================================================
    @Test
    public void anotherUser_approvesWithOwnRights() throws Exception {
        preparedOrConfirmedBy("P001", "C001");
        try (MockedConstruction<ActionAuthManager> loAuth = bothAuthorized()) {
            assertEquals("success", result(approve()));
            verify(prompt, never()).getUserApproval(any());
        }
    }

    @Test
    public void preparer_cannotApproveWithOwnRights_anOfficerMust() throws Exception {
        preparedOrConfirmedBy("U001");
        officerSignsIn("M001");
        try (MockedConstruction<ActionAuthManager> loAuth = bothAuthorized()) {
            assertEquals("success", result(approve()));
            verify(prompt).warning(contains(SELF_MESSAGE), eq("Authorization Required"));
            verify(prompt, times(1)).getUserApproval(gr);
        }
    }

    @Test
    public void confirmer_cannotApprove_whenTheOfficerSignInIsCancelled() throws Exception {
        preparedOrConfirmedBy("P001", "U001");
        when(prompt.getUserApproval(gr)).thenReturn(err("Cancelled"));
        try (MockedConstruction<ActionAuthManager> loAuth = bothAuthorized()) {
            assertEquals("Cancelled", approve().get("message"));
        }
    }

    @Test
    public void officerWhoConfirmed_cannotApprove() throws Exception {
        preparedOrConfirmedBy("U001", "M001");
        officerSignsIn("M001");
        try (MockedConstruction<ActionAuthManager> loAuth = bothAuthorized()) {
            JSONObject loJSON = approve();
            assertEquals("error", result(loJSON));
            assertTrue(String.valueOf(loJSON.get("message")).contains(SELF_MESSAGE));
        }
    }

    @Test
    public void officerWhoPrepared_cannotApprove_whenTheUserHasNoRights() throws Exception {
        preparedOrConfirmedBy("M001");
        officerSignsIn("M001");
        try (MockedConstruction<ActionAuthManager> loAuth = org.mockito.Mockito.mockConstruction(ActionAuthManager.class,
                (m, c) -> {
                    when(m.isAuthorized()).thenReturn(json("result", "false", "warning", "No rights"));
                    when(m.isAuthorized("M001", 4)).thenReturn(json("result", "true"));
                })) {
            assertEquals("error", result(approve()));
        }
    }

    @Test
    public void lookupFailure_stopsTheApproval() throws Exception {
        when(stub.audit.getPreparerAndConfirmerIds(anyString(), anyString()))
                .thenThrow(new SQLException("connection lost"));
        try (MockedConstruction<ActionAuthManager> loAuth = bothAuthorized()) {
            JSONObject loJSON = approve();
            assertEquals("error", result(loJSON));
            assertTrue(String.valueOf(loJSON.get("message")).contains("connection lost"));
            verify(prompt, never()).getUserApproval(any()); //no officer sign-in over a failed check
        }
    }

    @Test
    public void matrix_lookupFailure_stopsTheApproval() throws Exception {
        withMatrix();
        when(stub.audit.getPreparerAndConfirmerIds(anyString(), anyString()))
                .thenThrow(new SQLException("connection lost"));
        try (MockedConstruction<MatrixAuthChecker> loMatrix = org.mockito.Mockito.mockConstruction(MatrixAuthChecker.class,
                (m, c) -> {
                    when(m.loadAuth()).thenReturn(ok());
                    when(m.isAllowSys()).thenReturn(true);
                })) {
            assertEquals("connection lost", approve().get("message"));
            verify(loMatrix.constructed().get(0), never()).authTrans(anyString(), anyString());
            verify(prompt, never()).getUserApproval(any());
        }
    }

    // =====================================================================
    // Only approval is checked; General keeps allowing it
    // =====================================================================
    @Test
    public void otherStatusChanges_areNotChecked() throws Exception {
        preparedOrConfirmedBy("U001");
        try (MockedConstruction<ActionAuthManager> loAuth = bothAuthorized()) {
            assertEquals("success", result(po.authorizeStatus(PurchaseOrderStatus.CONFIRMED, "", "Confirm",
                    new MatrixAuthChecker[1])));
            verify(stub.audit, never()).getPreparerAndConfirmerIds(anyString(), anyString());
        }
    }

    @Test
    public void general_stillAllowsSelfApproval() throws Exception {
        TestGeneralPO loGeneral = new TestGeneralPO();
        loGeneral.wire(gr, master);
        loGeneral.setUserPrompt(prompt);
        loGeneral.mode(EditMode.READY);
        loGeneral.parent(false);
        try (MockedConstruction<ActionAuthManager> loAuth = bothAuthorized()) {
            assertEquals("success", result(loGeneral.authorizeStatus(PurchaseOrderStatus.APPROVED, "", "Approve",
                    new MatrixAuthChecker[1])));
            verify(loGeneral.stub.audit, never()).getPreparerAndConfirmerIds(anyString(), anyString());
            verify(prompt, never()).getUserApproval(any());
        }
    }

    @Test
    public void motorcycle_blocksSelfApproval() {
        assertFalse(new PurchaseOrderMC().isSelfApprovalAllowed());
        assertTrue(new PurchaseOrderGeneral().isSelfApprovalAllowed());
    }

    // =====================================================================
    // Authorization matrix path
    // =====================================================================
    @Test
    public void matrix_preparerDoesNotSign_anOfficerDoes() throws Exception {
        withMatrix();
        preparedOrConfirmedBy("U001");
        officerSignsIn("M001");
        try (MockedConstruction<MatrixAuthChecker> loMatrix = org.mockito.Mockito.mockConstruction(MatrixAuthChecker.class,
                (m, c) -> {
                    when(m.loadAuth()).thenReturn(ok());
                    when(m.isAuthOkay()).thenReturn(false, true);
                    when(m.isAllowSys()).thenReturn(true);
                    when(m.authTrans(eq("PO1"), anyString())).thenReturn(ok());
                })) {
            assertEquals("success", result(approve()));
            MatrixAuthChecker loCheck = loMatrix.constructed().get(0);
            verify(loCheck, never()).authTrans("PO1", "U001");
            verify(loCheck).authTrans("PO1", "M001");
            verify(prompt).warning(contains(SELF_MESSAGE), eq("Authorization Required"));
        }
    }

    @Test
    public void matrix_officerWhoConfirmed_doesNotSign() throws Exception {
        withMatrix();
        preparedOrConfirmedBy("U001", "M001");
        officerSignsIn("M001");
        try (MockedConstruction<MatrixAuthChecker> loMatrix = org.mockito.Mockito.mockConstruction(MatrixAuthChecker.class,
                (m, c) -> {
                    when(m.loadAuth()).thenReturn(ok());
                    when(m.isAllowSys()).thenReturn(true);
                    when(m.authTrans(eq("PO1"), anyString())).thenReturn(ok());
                })) {
            assertEquals("error", result(approve()));
            verify(loMatrix.constructed().get(0), never()).authTrans(eq("PO1"), anyString());
            assertTrue(stub.statuses.isEmpty());
        }
    }

    @Test
    public void matrix_anotherUserSignsDirectly() throws Exception {
        withMatrix();
        preparedOrConfirmedBy("P001");
        try (MockedConstruction<MatrixAuthChecker> loMatrix = org.mockito.Mockito.mockConstruction(MatrixAuthChecker.class,
                (m, c) -> {
                    when(m.loadAuth()).thenReturn(ok());
                    when(m.isAuthOkay()).thenReturn(false, true);
                    when(m.isAllowSys()).thenReturn(true);
                    when(m.authTrans("PO1", "U001")).thenReturn(ok());
                })) {
            assertEquals("success", result(approve()));
            verify(prompt, never()).getUserApproval(any());
        }
    }
}
