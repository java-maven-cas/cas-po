package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.po.controller.TestKit.row;
import static ph.com.guanzongroup.cas.po.controller.TestKit.rows;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import org.junit.Test;

/** Who prepared and who confirmed a PO, as user IDs (WI-0020 Phase A2). */
public class PurchaseOrderAuditTest {

    private static final String ENCRYPTED = "0123456789ABCDEF0123456789ABCDEF"; //32 characters: stored encrypted

    @Test
    @SuppressWarnings("unchecked")
    public void preparerAndConfirmers_areReadAsPlainUserIds() throws Exception {
        List<String> laSQL = new ArrayList<>();
        GRiderCAS loApp = mock(GRiderCAS.class);
        when(loApp.executeQuery(anyString())).thenAnswer(inv -> {
            laSQL.add(inv.getArgument(0));
            return rows(row("sModified", "U001"), row("sModified", ENCRYPTED), row("sModified", null),
                    row("sModified", ""));
        });
        when(loApp.Decrypt(ENCRYPTED)).thenReturn("U002");

        Set<String> laIds = new PurchaseOrderAudit(loApp, "PO").getPreparerAndConfirmerIds("PO_Master", "M00126000001");

        assertEquals(new HashSet<>(Arrays.asList("U001", "U002")), laIds);
        String lsSQL = laSQL.get(0);
        assertTrue(lsSQL, lsSQL.contains("xxxAuditLogMaster") && lsSQL.contains("ADD%NEW"));
        assertTrue(lsSQL, lsSQL.contains("Transaction_Status_History") && lsSQL.contains("cRefrStat"));
        assertTrue(lsSQL, lsSQL.contains("'M00126000001'") && lsSQL.contains("'PO_Master'"));
    }

    @Test
    public void failedLookup_isAnError() throws Exception {
        GRiderCAS loApp = mock(GRiderCAS.class);
        when(loApp.executeQuery(anyString())).thenReturn(null);
        try {
            new PurchaseOrderAudit(loApp, "PO").getPreparerAndConfirmerIds("PO_Master", "M00126000001");
            fail("expected an SQLException");
        } catch (SQLException ex) {
            assertTrue(ex.getMessage().contains("prepared"));
        }
    }
}
