package ph.com.guanzongroup.cas.po.ui;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.agent.systables.Model_Transaction_Attachment;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.constant.RecordStatus;
import ph.com.guanzongroup.cas.po.controller.POCancellation;
import ph.com.guanzongroup.cas.po.ui.model.ModelPOAttachment;
import ph.com.guanzongroup.cas.po.ui.utility.JFXUtil;

/**
 * WI-0024 (rules section 8, PC-BR-032): the Attachments tab of the six PO
 * Cancellation screens, the list (30%) and the preview (70%). Taken from the
 * quotation request's tab (cas-poqt RequestAttachmentsPane, WI-0022), which
 * is tied to that request.
 *
 * <p>
 * Every screen shows and downloads the files. Add, Remove and the type work
 * only while an open cancellation is being edited (New or Update); the
 * controller refuses them otherwise too.</p>
 *
 * <p>
 * Each screen calls {@link #refresh(boolean)} when its buttons are set: the
 * list is read again (and missing files downloaded) only when another
 * cancellation or edit mode is loaded, so unsaved additions are kept.</p>
 */
final class POCancellationAttachmentsPane {

    /** PDFs above this many pages are refused (as on the PO and quotation screens). */
    private static final int MAX_PDF_PAGES = 20;
    private static final String NO_FOLDER = "The attachment folder (sys.default.path.temp.attachments) is not set.";

    private final String psModule;
    private final Supplier<POCancellation> poController;
    private final TableView<ModelPOAttachment> poTable;
    private final TextField poNo;
    private final ComboBox<String> poType;
    private final StackPane poPreview;
    private final ImageView poImage;
    private final Button poAdd, poRemove, poDownload, poLeft, poRight;

    private final ObservableList<ModelPOAttachment> paData = FXCollections.observableArrayList();
    private double pnWidth = 0;
    private double pnHeight = 0;
    private String psLoadedKey = null;
    private boolean pbEditing = false;
    private boolean pbFilling = false;

    @SuppressWarnings("unchecked")
    POCancellationAttachmentsPane(String fsModule, Supplier<POCancellation> foController,
            TableView<?> foTable, TableColumn<?, ?> foNoColumn, TableColumn<?, ?> foFileColumn,
            TextField foNo, ComboBox<?> foType, StackPane foPreview, ImageView foImage,
            Button foAdd, Button foRemove, Button foDownload, Button foLeft, Button foRight) {
        psModule = fsModule;
        poController = foController;
        poTable = (TableView<ModelPOAttachment>) foTable;
        poNo = foNo;
        poType = (ComboBox<String>) foType;
        poPreview = foPreview;
        poImage = foImage;
        poAdd = foAdd;
        poRemove = foRemove;
        poDownload = foDownload;
        poLeft = foLeft;
        poRight = foRight;

        ((TableColumn<ModelPOAttachment, String>) foNoColumn).setCellValueFactory(loCell -> loCell.getValue().index01);
        ((TableColumn<ModelPOAttachment, String>) foFileColumn).setCellValueFactory(loCell -> loCell.getValue().index02);
        JFXUtil.setColumnCenter(foNoColumn);
        JFXUtil.setColumnLeft(foFileColumn);
        JFXUtil.setColumnsIndexAndDisableReordering(poTable);
        poTable.setItems(paData);
        poTable.getSelectionModel().selectedIndexProperty().addListener((obs, oldRow, newRow) -> {
            if (!pbFilling) {
                showSelected();
            }
        });

        poType.setItems(ModelPOAttachment.documentType);
        poType.setOnAction(event -> changeType());
        JFXUtil.initComboBoxCellDesignColor("#FF8201", poType);

        poPreview.widthProperty().addListener((obs, oldWidth, newWidth) -> pnWidth = newWidth.doubleValue());
        poPreview.heightProperty().addListener((obs, oldHeight, newHeight) -> pnHeight = newHeight.doubleValue());

        poAdd.setTooltip(new Tooltip("Add a file (open cancellation only)"));
        poAdd.setOnAction(event -> add());
        poRemove.setTooltip(new Tooltip("Remove the selected file (open cancellation only)"));
        poRemove.setOnAction(event -> remove());
        poDownload.setTooltip(new Tooltip("Save a copy of the selected file"));
        poDownload.setOnAction(event -> download());
        poLeft.setOnAction(event -> move(-1));
        poRight.setOnAction(event -> move(1));
        render();
    }

    /**
     * Shows the loaded cancellation's attachments; reads them again when
     * another cancellation or edit mode is loaded.
     *
     * @param fbEditing whether the screen is editing (New / Update)
     */
    void refresh(boolean fbEditing) {
        pbEditing = fbEditing;
        POCancellation loController = poController.get();
        if (loController == null) {
            return;
        }
        String lsKey = loController.getMaster().getTransactionNo() + "|" + loController.getEditMode();
        if (!lsKey.equals(psLoadedKey)) {
            psLoadedKey = lsKey;
            try {
                JSONObject loJSON = loController.loadAttachments();
                if (!"success".equals(loJSON.get("result"))) {
                    ShowMessageFX.Warning(null, psModule, (String) loJSON.get("message"));
                }
            } catch (SQLException | GuanzonException | RuntimeException ex) {
                Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
                ShowMessageFX.Error(null, psModule, MiscUtil.getException(ex));
            }
        }
        render();
    }

    /** Forgets the loaded cancellation (a new controller object was made). */
    void clear() {
        psLoadedKey = null;
        pbEditing = false;
        paData.clear();
        showFile(null);
    }

    private boolean canChange() {
        POCancellation loController = poController.get();
        return pbEditing && loController != null && "success".equals(loController.checkAttachmentChange().get("result"));
    }

    /** Fills the list with the active rows and keeps the selection. */
    private void render() {
        int lnSelected = poTable.getSelectionModel().getSelectedIndex();
        pbFilling = true;
        paData.clear();
        POCancellation loController = poController.get();
        int lnCount = 0;
        for (int lnCtr = 0; loController != null && lnCtr < loController.getTransactionAttachmentCount(); lnCtr++) {
            Model_Transaction_Attachment loModel = loController.TransactionAttachmentList(lnCtr).getModel();
            if (RecordStatus.INACTIVE.equals(loModel.getRecordStatus())) {
                continue;
            }
            lnCount++;
            paData.add(new ModelPOAttachment(String.valueOf(lnCount), String.valueOf(loModel.getFileName()), String.valueOf(lnCtr)));
        }
        if (!paData.isEmpty()) {
            JFXUtil.selectAndFocusRow(poTable, Math.max(0, Math.min(lnSelected, paData.size() - 1)));
        }
        pbFilling = false;

        boolean lbChange = canChange();
        JFXUtil.setDisabled(!lbChange || paData.isEmpty(), poType);
        poAdd.setDisable(!lbChange);
        poRemove.setDisable(!lbChange || paData.isEmpty());
        poDownload.setDisable(paData.isEmpty());
        showSelected();
    }

    /** The controller row of the selected line, or -1. */
    private int selectedRow() {
        int lnIndex = poTable.getSelectionModel().getSelectedIndex();
        if (lnIndex < 0 || lnIndex >= paData.size()) {
            return -1;
        }
        return Integer.parseInt(paData.get(lnIndex).getIndex03());
    }

    private void showSelected() {
        int lnRow = selectedRow();
        if (lnRow < 0) {
            poNo.clear();
            pbFilling = true;
            poType.getSelectionModel().clearSelection();
            pbFilling = false;
            showFile(null);
            return;
        }
        Model_Transaction_Attachment loModel = poController.get().TransactionAttachmentList(lnRow).getModel();
        poNo.setText(paData.get(poTable.getSelectionModel().getSelectedIndex()).getIndex01());
        pbFilling = true;
        
        if(poType.getItems() == null){
            poType.setItems(ModelPOAttachment.documentType);
        }
        
        poType.getSelectionModel().select(typeIndex(loModel.getDocumentType(), poType.getItems().size()));
        pbFilling = false;
        showFile(attachmentFolder() == null ? null : new File(attachmentFolder(), String.valueOf(loModel.getFileName())));
    }

    /** The list index of a type code ("0000" + index); 0 (Other) when unknown. */
    static int typeIndex(String fsType, int fnTypes) {
        try {
            int lnType = fsType == null || fsType.trim().isEmpty() ? 0 : Integer.parseInt(fsType.trim());
            return lnType >= 0 && lnType < fnTypes ? lnType : 0;
        } catch (NumberFormatException ex) {
            Logger.getLogger(POCancellationAttachmentsPane.class.getName()).log(Level.WARNING, "Unknown document type " + fsType, ex);
            return 0;
        }
    }

    /** The type code of a list index (NOTE: "000" + index, as on the PO and quotation screens). */
    static String typeCode(int fnIndex) {
        return "000" + fnIndex;
    }

    /** Shows an image or a PDF in the preview; an empty preview for no file. */
    private void showFile(File foFile) {
        JFXUtil.resetImageBounds(poImage, poPreview);
        if (foFile == null || !foFile.exists()) {
            poImage.setImage(null);
            arrows();
            return;
        }
        if (foFile.getName().toLowerCase().endsWith(".pdf")) {
            JFXUtil.PDFViewConfig(foFile.getPath(), poPreview, poLeft, poRight, pnWidth, pnHeight);
            return;
        }
        Image loImage = new Image(foFile.toURI().toString());
        poImage.setImage(loImage);
        if (pnWidth > 0 && pnHeight > 0) {
            JFXUtil.adjustImageSize(loImage, poImage, pnWidth, pnHeight);
        }
        arrows();
    }

    /** The image and the arrows back in the preview (a PDF replaces them). */
    private void arrows() {
        poPreview.getChildren().setAll(poImage, poLeft, poRight);
        StackPane.setAlignment(poLeft, Pos.CENTER_LEFT);
        StackPane.setAlignment(poRight, Pos.CENTER_RIGHT);
        StackPane.setMargin(poLeft, new Insets(0, 0, 0, 10));
        StackPane.setMargin(poRight, new Insets(0, 10, 0, 0));
    }

    private void move(int fnStep) {
        int lnIndex = poTable.getSelectionModel().getSelectedIndex() + fnStep;
        if (lnIndex >= 0 && lnIndex < paData.size()) {
            JFXUtil.selectAndFocusRow(poTable, lnIndex);
        }
    }

    private void changeType() {
        if (pbFilling) {
            return;
        }
        int lnRow = selectedRow();
        int lnType = poType.getSelectionModel().getSelectedIndex();
        if (lnRow < 0 || lnType < 0) {
            return;
        }
        JSONObject loJSON = poController.get().setAttachmentType(lnRow, typeCode(lnType));
        if (!"success".equals(loJSON.get("result"))) {
            ShowMessageFX.Warning(null, psModule, (String) loJSON.get("message"));
            showSelected();
        }
    }

    private void add() {
        JSONObject loJSON = poController.get().checkAttachmentChange();
        if (!pbEditing || !"success".equals(loJSON.get("result"))) {
            ShowMessageFX.Warning(null, psModule, pbEditing ? (String) loJSON.get("message") : POCANCEL_NOT_EDITING);
            return;
        }
        if (attachmentFolder() == null) {
            ShowMessageFX.Error(null, psModule, NO_FOLDER);
            return;
        }
        FileChooser loChooser = new FileChooser();
        loChooser.setTitle("Choose Attachment");
        loChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Image or PDF Files", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.pdf"));
        File loFile = loChooser.showOpenDialog(window());
        if (loFile == null) {
            return;
        }
        String lsName = loFile.getName();
        for (ModelPOAttachment loLine : paData) {
            if (lsName.equals(loLine.getIndex02())) {
                ShowMessageFX.Warning(null, psModule, "File name already exists.");
                return;
            }
        }
        try {
            if (lsName.toLowerCase().endsWith(".pdf")) {
                try (PDDocument loPdf = PDDocument.load(loFile)) {
                    if (loPdf.getNumberOfPages() > MAX_PDF_PAGES) {
                        ShowMessageFX.Warning(null, psModule, "PDF exceeds maximum allowed pages.");
                        return;
                    }
                }
            }
            Path loFolder = Paths.get(attachmentFolder());
            Files.createDirectories(loFolder);
            Files.copy(loFile.toPath(), loFolder.resolve(lsName), StandardCopyOption.REPLACE_EXISTING);
            int lnRow = poController.get().addAttachment(lsName);
            if (lnRow < 0) {
                ShowMessageFX.Warning(null, psModule, "Unable to add the attachment " + lsName + ".");
                return;
            } else {
                poController.get().Attachments().get(lnRow).getModel().setDocumentType("0"); //select others by default
            }
            render();
            for (int lnCtr = 0; lnCtr < paData.size(); lnCtr++) {
                if (String.valueOf(lnRow).equals(paData.get(lnCtr).getIndex03())) {
                    JFXUtil.selectAndFocusRow(poTable, lnCtr);
                }
            }
        } catch (IOException | SQLException | GuanzonException | RuntimeException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, psModule, MiscUtil.getException(ex));
        }
    }

    private void remove() {
        int lnRow = selectedRow();
        if (lnRow < 0) {
            return;
        }
        if (!ShowMessageFX.YesNo(null, psModule, "Remove the selected attachment?")) {
            return;
        }
        JSONObject loJSON = poController.get().removeAttachment(lnRow);
        if (!"success".equals(loJSON.get("result"))) {
            ShowMessageFX.Warning(null, psModule, (String) loJSON.get("message"));
            return;
        }
        render();
    }

    /** Saves a copy of the selected file where the user picks. */
    private void download() {
        int lnRow = selectedRow();
        if (lnRow < 0) {
            return;
        }
        String lsName = String.valueOf(poController.get().TransactionAttachmentList(lnRow).getModel().getFileName());
        if (attachmentFolder() == null) {
            ShowMessageFX.Error(null, psModule, NO_FOLDER);
            return;
        }
        File loSource = new File(attachmentFolder(), lsName);
        if (!loSource.exists()) {
            ShowMessageFX.Warning(null, psModule, "The file " + lsName + " is not available on this computer.");
            return;
        }
        FileChooser loChooser = new FileChooser();
        loChooser.setTitle("Save Attachment");
        loChooser.setInitialFileName(lsName);
        File loTarget = loChooser.showSaveDialog(window());
        if (loTarget == null) {
            return;
        }
        try {
            Files.copy(loSource.toPath(), loTarget.toPath(), StandardCopyOption.REPLACE_EXISTING);
            ShowMessageFX.Information(null, psModule, "The attachment was saved to " + loTarget + ".");
        } catch (IOException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(null, psModule, MiscUtil.getException(ex));
        }
    }

    private static final String POCANCEL_NOT_EDITING = "Click Update (or New) to add or remove attachments.";

    private Window window() {
        return poTable.getScene() == null ? null : poTable.getScene().getWindow();
    }

    /** The local attachment folder (sys.default.path.temp.attachments), or null when not set. */
    private static String attachmentFolder() {
        String lsFolder = System.getProperty("sys.default.path.temp.attachments");
        return lsFolder == null || lsFolder.isEmpty() ? null : lsFolder;
    }
}
