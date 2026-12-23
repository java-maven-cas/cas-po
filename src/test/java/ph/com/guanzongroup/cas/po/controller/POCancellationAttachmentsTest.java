package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.po.controller.TestKit.ok;

import java.sql.SQLException;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.constant.EditMode;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Master;
import ph.com.guanzongroup.cas.po.status.POCancellationStatus;

/**
 * WI-0024 slice 3 (rules section 8, PC-BR-032): PO Cancellation attachments
 * are shown at every status and changed only while an open cancellation is
 * being edited; they are saved with the cancellation.
 */
public class POCancellationAttachmentsTest {

    private POCancellation cancellation;
    private PurchaseOrderAttachments attachments;
    private Model_PO_Cancellation_Master master;

    @Before
    public void setUp() throws Exception {
        cancellation = mock(POCancellation.class, CALLS_REAL_METHODS);
        attachments = mock(PurchaseOrderAttachments.class);
        master = mock(Model_PO_Cancellation_Master.class);
        when(master.getTransactionNo()).thenReturn("C001");
        when(master.getTransactionStatus()).thenReturn(POCancellationStatus.OPEN);
        doReturn(master).when(cancellation).getMaster();
        doReturn(attachments).when(cancellation).createAttachments();
        when(attachments.load(anyString(), anyBoolean())).thenReturn(ok());
        when(attachments.remove(anyInt())).thenReturn(ok());
        when(attachments.add(anyString(), anyString())).thenReturn(0);
    }

    private void mode(int fnMode) {
        doReturn(fnMode).when(cancellation).getEditMode();
    }

    private static void assertNotOpen(JSONObject foJSON) {
        assertEquals("error", foJSON.get("result"));
        assertEquals(POCancellation.ATTACHMENT_NOT_OPEN, foJSON.get("message"));
    }

    @Test
    public void aNewCancellationTakesFiles() {
        mode(EditMode.ADDNEW);
        assertEquals("success", cancellation.checkAttachmentChange().get("result"));
    }

    @Test
    public void anOpenCancellationInUpdateTakesFiles() {
        mode(EditMode.UPDATE);
        assertEquals("success", cancellation.checkAttachmentChange().get("result"));
    }

    @Test
    public void filesAreNotChangedWhenNotEditingOrNotOpen() {
        mode(EditMode.READY);
        assertNotOpen(cancellation.checkAttachmentChange());
        mode(EditMode.UPDATE);
        for (String lsStatus : new String[]{POCancellationStatus.CONFIRMED, POCancellationStatus.CANCELLED, POCancellationStatus.VOID}) {
            when(master.getTransactionStatus()).thenReturn(lsStatus);
            assertNotOpen(cancellation.checkAttachmentChange());
        }
    }

    @Test
    public void addRemoveAndTypeAreRefusedWhenNotOpen() throws Exception {
        mode(EditMode.READY);
        assertEquals(-1, cancellation.addAttachment("dr.pdf"));
        assertNotOpen(cancellation.removeAttachment(0));
        assertNotOpen(cancellation.setAttachmentType(0, "0001"));
        verify(attachments, never()).add(anyString(), anyString());
        verify(attachments, never()).remove(anyInt());
    }

    @Test
    public void addingLinksTheFileToTheCancellation() throws Exception {
        mode(EditMode.UPDATE);
        assertEquals(0, cancellation.addAttachment("dr.pdf"));
        verify(attachments).add("dr.pdf", "C001");
        assertEquals(-1, cancellation.addAttachment(" "));
    }

    @Test
    public void removingGoesToTheAttachmentList() {
        mode(EditMode.UPDATE);
        assertEquals("success", cancellation.removeAttachment(1).get("result"));
        verify(attachments).remove(1);
    }

    @Test
    public void aTypeNeedsARow() {
        mode(EditMode.UPDATE);
        assertEquals("No transaction attachment selected.", cancellation.setAttachmentType(0, "0001").get("message"));
    }

    @Test
    public void aSavedCancellationLoadsItsFilesForUpdateOnlyWhenEditing() throws Exception {
        mode(EditMode.READY);
        cancellation.loadAttachments();
        verify(attachments).load("C001", false);
        mode(EditMode.UPDATE);
        cancellation.loadAttachments();
        verify(attachments).load("C001", true);
    }

    @Test
    public void aNewCancellationHasNoFilesToLoad() throws Exception {
        mode(EditMode.ADDNEW);
        assertEquals("success", cancellation.loadAttachments().get("result"));
        verify(attachments).reset();
        verify(attachments, never()).load(anyString(), anyBoolean());
    }

    @Test
    public void savingWithoutAttachmentsChangesNothing() throws Exception {
        assertEquals("success", cancellation.saveOthers().get("result"));
        verify(attachments, never()).save();
    }

    @Test
    public void attachmentsAreSavedWithTheCancellation() throws Exception {
        cancellation.Attachments();
        when(attachments.getCount()).thenReturn(1);
        when(attachments.save()).thenReturn(ok());
        assertEquals("success", cancellation.saveOthers().get("result"));
        verify(attachments).save();
    }

    @Test
    public void aFailedAttachmentSaveIsAnError() throws Exception {
        cancellation.Attachments();
        when(attachments.getCount()).thenReturn(1);
        when(attachments.save()).thenThrow(new SQLException("disk full"));
        JSONObject loJSON = cancellation.saveOthers();
        assertEquals("error", loJSON.get("result"));
        String lsMessage = String.valueOf(loJSON.get("message"));
        org.junit.Assert.assertTrue(lsMessage, lsMessage.startsWith("Unable to save the attachments: ") && lsMessage.contains("disk full"));
    }
}
