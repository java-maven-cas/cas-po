package ph.com.guanzongroup.cas.po.ui;

import ph.com.guanzongroup.cas.po.ui.utility.ScreenShortcuts;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenFooter;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenAccess;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenSignals;
import ph.com.guanzongroup.cas.po.ui.utility.JFXUtil;
import java.lang.reflect.Field;
import java.net.URL;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanPropertyBase;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Pagination;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import static javafx.scene.input.KeyCode.DOWN;
import static javafx.scene.input.KeyCode.ENTER;
import static javafx.scene.input.KeyCode.F3;
import static javafx.scene.input.KeyCode.TAB;
import static javafx.scene.input.KeyCode.UP;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.base.CommonUtils;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.LogWrapper;
import ph.com.guanzongroup.appdriver.constant.EditMode;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.cas.invx.model.Model_Inv_Master;
import ph.com.guanzongroup.cas.invx.model.Model_Inventory;
import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.cas.po.controller.POCancellation;
import ph.com.guanzongroup.cas.po.status.POCancellationStatus;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Detail;
import ph.com.guanzongroup.cas.po.model.Model_PO_Cancellation_Master;
import ph.com.guanzongroup.cas.po.services.POController;

/**
 * FXML Controller class
 *
 * @author User
 */
public class POCancellation_ConfirmationController implements Initializable, ScreenInterface {

    /** cas-app's "close this tab" (integsys used unloadForm). */
    private Runnable poOnClose;

    @Override
    public void setOnClose(Runnable foOnClose) {
        poOnClose = foOnClose;
    }

    /** Closes the screen: cas-app's tab, else the window it is in. */
    private void closeScreen(javafx.scene.Node foNode) {
        if (poOnClose != null) {
            poOnClose.run();
        } else if (foNode.getScene() != null) {
            ((javafx.stage.Stage) foNode.getScene().getWindow()).close();
        }
    }

    private GRiderCAS poApp;
    private LogWrapper poLogWrapper;
    private String psFormName = "PO Cancellation Confirmation";
    private String psIndustryID;
    private String psCompanyID;
    private String psCategoryID;
    private Control lastFocusedControl;
    private POCancellation poAppController;
    private ObservableList<Model_PO_Cancellation_Master> paPurchaseCancel;
    private ObservableList<Model_PO_Cancellation_Detail> paTransactionDetail;
    private FilteredList<Model_PO_Cancellation_Master> filteredPurchaseCancel;
    private int pnSelectMaster, pnEditMode, pnTransactionDetail, pgRowSelect;

    private static final int ROWS_PER_PAGE = 50;


    @FXML
    private AnchorPane apMainAnchor, apBrowse, apMaster, apDetail,
            apButton, apCenter, apTransaction;

    @FXML
    private TextField tfSearchTransaction, tfSearchSupplier, tfSearchReferNo,
            tfTransactionNo, tfSupplier, tfReferenceNo, tfDestination, tfTransactionAmount,
            tfCancelAmount, tfBarcode, tfDescription, tfBrand, tfModel, tfColor, tfCost, tfOrderQty,
            tfServedQty, tfCanceledQty, tfClass, tfAMC, tfROQ, tfCategory, tfInventoryType, tfMeasure,
            tfQuantity;

    @FXML
    private DatePicker dpTransactionDate, dpReferenceDate;

    @FXML
    private Label lblSource, lblStatus;

    @FXML
    private Button btnSearch, btnBrowse, btnConfirm, btnVoid, btnCancel, btnTag, btnHistory, btnUpdate, btnSave,
            btnRetrieve, btnClose;

    @FXML
    private TextArea taRemarks;

    @FXML
    private TableView<Model_PO_Cancellation_Detail> tblViewDetails;

    //WI-0024 (PC-BR-032): the Attachments tab
    @FXML
    private javafx.scene.control.TableView<?> tblAttachments;
    @FXML
    private javafx.scene.control.TableColumn<?, ?> tblRowNoAttachment, tblFileNameAttachment;
    @FXML
    private javafx.scene.control.TextField tfAttachmentNo;
    @FXML
    private javafx.scene.control.ComboBox<String> cmbAttachmentType;
    @FXML
    private javafx.scene.layout.StackPane stackPane1;
    @FXML
    private javafx.scene.image.ImageView imageView;
    @FXML
    private javafx.scene.control.Button btnAddAttachment, btnRemoveAttachment, btnDownloadAttachment, btnArrowLeft, btnArrowRight;
    private POCancellationAttachmentsPane poAttachmentsPane;
    @FXML
    private Button btnPrint; //WI-0024 slice 4: the cancellation printout

    @FXML
    private TableColumn<Model_PO_Cancellation_Detail, String> tblColDetailNo, tblColDetailBarcode, tblColDetailDescription,
            tblColDetailOrderQty, tblColDetailCancelQty, tblColDetailCost, tblColDetailTotal,
            //WI-0024 slice 3: the PO line's received, cancelled and outstanding quantities
            tblColDetailReceivedQty, tblColDetailPOCancelQty, tblColDetailOutstandingQty;

    @FXML
    private TableView<Model_PO_Cancellation_Master> tblTransaction;

    @FXML
    private TableColumn<Model_PO_Cancellation_Master, String> tblColNo, tblColTransactionNo, tblColDate, tblColReference, tblColItems;

    @FXML
    private Pagination pgTransaction;

    /** cas-app asks before closing the tab or switching while a transaction is new or being edited. */
    @Override
    public boolean hasUnsavedChanges() {
        return pnEditMode == EditMode.ADDNEW || pnEditMode == EditMode.UPDATE;
    }

    @Override
    public void setGRider(GRiderCAS foValue) {
        poApp = foValue;
    }

    @Override
    public void setIndustryID(String fsValue) {
        psIndustryID = fsValue;
    }

    @Override
    public void setCompanyID(String fsValue) {
        psCompanyID = fsValue;
    }

    @Override
    public void setCategoryID(String fsValue) {
        psCategoryID = fsValue;
    }

    /**
     * Initializes the controller class.
     */
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        //Enter in Remarks and the date fields goes to the next field (owner 2026-12-10)
        ScreenShortcuts.tabOutOf(taRemarks);
        ScreenShortcuts.enterMovesOn(dpTransactionDate, dpReferenceDate);

        try {
            poLogWrapper = new LogWrapper(psFormName, psFormName);
            poAppController = new POController(poApp, poLogWrapper).POCancellation();

            //initlalize and validate transaction objects from class controller
            if (!isJSONSuccess(poAppController.initTransaction(), psFormName)) {
                closeScreen(apMainAnchor);
            }

            //background thread
            Platform.runLater(() -> {
                poAppController.setTransactionStatus("01");
                //initialize logged in category
                poAppController.setIndustryID(psIndustryID);
                poAppController.setCompanyID(psCompanyID);
                poAppController.setCategoryID(psCategoryID);

            });
            initializeTableDetail();
            poAttachmentsPane = new POCancellationAttachmentsPane(psFormName, () -> poAppController,
                    tblAttachments, tblRowNoAttachment, tblFileNameAttachment, tfAttachmentNo, cmbAttachmentType,
                    stackPane1, imageView, btnAddAttachment, btnRemoveAttachment, btnDownloadAttachment, btnArrowLeft, btnArrowRight);
            initializeTablePurchase();
            initControlEvents();

        } catch (SQLException | GuanzonException e) {
            Logger.getLogger(POCancellation_ConfirmationController.class.getName()).log(Level.SEVERE, null, e);
            poLogWrapper.severe(psFormName + " :" + e.getMessage());
            if (Platform.isFxApplicationThread()) {
                ShowMessageFX.Warning(MiscUtil.getException(e), psFormName, null);
            } else {
                Platform.runLater(() -> ShowMessageFX.Warning(MiscUtil.getException(e), psFormName, null));
            }
        }
        //user access: hide the buttons of the actions this user may not use (keys as in PurchaseOrderScreens)
        ScreenAccess.of(poApp, this)
                .action("UPDATE", btnUpdate)
                .action("CONFIRM", btnConfirm)
                .action("VOID", btnVoid)
                .action("PRINT", btnPrint)
                .apply();
        ScreenShortcuts.on(apMainAnchor).add(btnPrint, "Shortcut+P");
    }

    @FXML
    void tblTransaction_MouseClicked(MouseEvent e) {
        pnSelectMaster = tblTransaction.getSelectionModel().getSelectedIndex();
        if (pnSelectMaster < 0) {
            return;
        }
        pgRowSelect = pnSelectMaster + pgTransaction.getCurrentPageIndex() * ROWS_PER_PAGE;
        if (pgRowSelect < 0) {
            return;
        }

        if (e.getClickCount() == 2 && !e.isConsumed()) {
            try {
                if (poAppController.getMaster().getSourceNo() != null) {
                    if (!poAppController.getMaster().getSourceNo().isEmpty()) {

                        if (ShowMessageFX.OkayCancel(null, "Search Transaction! by Transaction", "Are you sure you want to replace loaded Transaction?") == false) {
                            return;
                        }
                    }
                }

                e.consume();
                if (!isJSONSuccess(poAppController.OpenTransaction(
                        filteredPurchaseCancel.get(pgRowSelect).getTransactionNo()),
                        psFormName)) {
//                    ShowMessageFX.Information("Failed to add detail", psFormName, null);
                    return;
                }

                getLoadedTransaction();
                initButtonDisplay(poAppController.getEditMode());
            } catch (CloneNotSupportedException | SQLException | GuanzonException ex) {

                poLogWrapper.severe(psFormName + " :" + ex.getMessage());
                if (Platform.isFxApplicationThread()) {
                    ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null);
                } else {
                    Platform.runLater(() -> ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null));
                }

            }

        }

        return;
    }

    @FXML
    void ontblDetailClicked(MouseEvent e) {
        try {
            pnTransactionDetail = tblViewDetails.getSelectionModel().getSelectedIndex() + 1;
            if (pnTransactionDetail <= 0) {
                return;
            }

            loadSelectedTransactionDetail(pnTransactionDetail);
        } catch (SQLException | GuanzonException | CloneNotSupportedException ex) {
            poLogWrapper.severe(psFormName + " :" + ex.getMessage());
            if (Platform.isFxApplicationThread()) {
                ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null);
            } else {
                Platform.runLater(() -> ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null));
            }
        }
    }

    @FXML
    private void cmdButton_Click(ActionEvent event) {
        try {
            //get button id
            String btnID = ((Button) event.getSource()).getId();
            switch (btnID) {
                case "btnSearch":
                    if (lastFocusedControl == null) {
                        ShowMessageFX.Information(null, psFormName,
                                "Search unavailable. Please ensure a searchable field is selected or focused before proceeding..");
                        return;
                    }

                    switch (lastFocusedControl.getId()) {
                        case "tfReferenceNo":
                            if (!isJSONSuccess(poAppController.searchTransactionOrder(tfReferenceNo.getText().trim(), true, false),
                                    "Initialize Search Reference! ")) {
                                return;
                            }
                            loadTransactionMaster();
                            break;
                        case "tfBarcode":
                            if (!isJSONSuccess(poAppController.searchDetailByPO(pnTransactionDetail, tfBarcode.getText().trim(), true),
                                    "Initialize Search Barcode! ")) {
                                return;
                            }
                            loadTransactionMaster();
                            break;
                        case "tfDescription":
                            if (!isJSONSuccess(poAppController.searchDetailByPO(pnTransactionDetail, tfDescription.getText(), false),
                                    "Initialize Search Description! ")) {
                                return;
                            }
                            reloadTableDetail();
                            loadSelectedTransactionDetail(pnTransactionDetail);
                            break;

                    }
                    break;

                case "btnBrowse":
                    if (lastFocusedControl == null) {
                        if (!tfTransactionNo.getText().isEmpty()) {
                            if (ShowMessageFX.OkayCancel(null, "Search Transaction! by Transaction", "Are you sure you want to replace loaded Transaction?") == false) {
                                return;
                            }
                        }
                        if (!isJSONSuccess(poAppController.searchTransaction(tfSearchTransaction.getText(), true, true),
                                "Initialize Search Source No! ")) {
                            return;
                        }

                        getLoadedTransaction();
                        initButtonDisplay(poAppController.getEditMode());
                        return;
                    }

                    switch (lastFocusedControl.getId()) {
                        case "tfSearchTransaction":
                            if (!tfTransactionNo.getText().isEmpty()) {
                                if (ShowMessageFX.OkayCancel(null, "Search Transaction! by Transaction", "Are you sure you want to replace loaded Transaction?") == false) {
                                    return;
                                }
                            }
                            if (!isJSONSuccess(poAppController.searchTransaction(tfSearchTransaction.getText(), true, true),
                                    "Initialize Search Source No! ")) {
                                return;
                            }

                            getLoadedTransaction();
                            initButtonDisplay(poAppController.getEditMode());
                            break;
                        case "tfSearchSupplier":
                            if (!tfTransactionNo.getText().isEmpty()) {
                                if (ShowMessageFX.OkayCancel(null, "Search Transaction! by Supplier", "Are you sure you want to replace loaded Transaction?") == false) {
                                    return;
                                }
                            }
                            if (!isJSONSuccess(poAppController.searchTransaction(tfSearchSupplier.getText(), false, false),
                                    "Initialize Search Transaction! ")) {
                                return;
                            }

                            getLoadedTransaction();
                            initButtonDisplay(poAppController.getEditMode());
                            break;
                        case "tfSearchReferNo":
                            if (!tfTransactionNo.getText().isEmpty()) {
                                if (ShowMessageFX.OkayCancel(null, "Search Transaction! by Reference", "Are you sure you want to replace loaded Transaction?") == false) {
                                    return;
                                }
                            }
                            if (!isJSONSuccess(poAppController.searchTransaction(tfSearchReferNo.getText(), true, false),
                                    "Initialize Search Transaction! ")) {
                                return;
                            }

                            getLoadedTransaction();
                            initButtonDisplay(poAppController.getEditMode());
                            break;
                        default:
                            if (!tfTransactionNo.getText().isEmpty()) {
                                if (ShowMessageFX.OkayCancel(null, "Search Transaction! by Transaction", "Are you sure you want to replace loaded Transaction?") == false) {
                                    return;
                                }
                            }
                            if (!isJSONSuccess(poAppController.searchTransaction(tfTransactionNo.getText(), true, true),
                                    "Initialize Search Source No! ")) {
                                return;
                            }

                            getLoadedTransaction();
                            initButtonDisplay(poAppController.getEditMode());
                            break;
                    }
                    break;
                case "btnConfirm":
                    if (tfTransactionNo.getText().isEmpty()) {
                        ShowMessageFX.Information("Please load transaction before proceeding..", null, "Issuance Approval");
                        return;
                    }

                    if (!poAppController.getMaster().getTransactionStatus().equalsIgnoreCase(POCancellationStatus.OPEN)) {
                        ShowMessageFX.Information("Status was already " + POCancellationStatus.STATUS.get(Integer.parseInt(poAppController.getMaster().getTransactionStatus())).toLowerCase(), null, "Issuance Approval");
                        return;
                    }

                    if (ShowMessageFX.YesNo(null, psFormName, "Are you sure you want to confirm transaction?") == true) {
                        if (!isJSONSuccess(ScreenSignals.changed(poAppController.CloseTransaction()), "Initialize Close Transaction")) {
                            return;
                        }
                        getLoadedTransaction();
                        pnEditMode = poAppController.getEditMode();
                        break;
                    }
                    break;
                case "btnVoid":
                    if (tfTransactionNo.getText().isEmpty()) {
                        ShowMessageFX.Information("Please load transaction before proceeding..", null, "Issuance Approval");
                        return;
                    }

                    if (ShowMessageFX.YesNo(null, psFormName, "Are you sure you want to Void/Cancel transaction?") == true) {
                        if (btnVoid.getText().equals("Void")) {
                            if (!isJSONSuccess(ScreenSignals.changed(poAppController.VoidTransaction()), "Initialize Void Transaction")) {
                                return;
                            }
                        } else {
                            //WI-0024 (rules section 7): a confirmed cancellation is cancelled with the reason
                            String lsReason = ShowMessageFX.InputText("Reason for the cancellation:", psFormName, null);
                            if (lsReason == null || lsReason.trim().isEmpty()) {
                                return;
                            }
                            if (!isJSONSuccess(ScreenSignals.changed(poAppController.CancelTransaction(lsReason)), "Initialize Cancel Transaction")) {
                                return;
                            }

                        }
                        getLoadedTransaction();
                        pnEditMode = poAppController.getEditMode();
                        break;
                    }
                    break;

                case "btnUpdate":
                    if (poAppController.getMaster().getTransactionNo() == null || poAppController.getMaster().getTransactionNo().isEmpty()) {
                        ShowMessageFX.Information("Please load transaction before proceeding..", psFormName, "");
                        return;
                    }
                    poAppController.OpenTransaction(poAppController.getMaster().getTransactionNo());
                    if (!isJSONSuccess(poAppController.UpdateTransaction(), "Initialize UPdate Transaction")) {
                        return;
                    }

                    if (!isJSONSuccess(poAppController.retrieveDetail(), "Initialize retrieve Purchase Transaction transaction")) {

                    }
                    getLoadedTransaction();
                    pnEditMode = poAppController.getEditMode();
                    break;

                case "btnSave":
                    if (tfTransactionNo.getText().isEmpty()) {
                        ShowMessageFX.Information("Please load transaction before proceeding..", psFormName, "");
                        return;
                    }

                    if (!isJSONSuccess(ScreenSignals.changed(poAppController.SaveTransaction()), "Initialize Save Transaction")) {
                        return;
                    }

                    if (ShowMessageFX.OkayCancel(null, psFormName, "Do you want to Confirm transaction?") == true) {
                        if (!isJSONSuccess(ScreenSignals.changed(poAppController.CloseTransaction()), "Initialize Close Transaction")) {
                            return;
                        }

                    }

                    getLoadedTransaction();
                    pnEditMode = poAppController.getEditMode();

                    break;

                case "btnCancel":
                    if (ShowMessageFX.OkayCancel(null, psFormName, "Do you want to disregard changes?") == true) {
                        poAppController = new POController(poApp, poLogWrapper).POCancellation();
                        poAppController.setTransactionStatus("01");

                        if (!isJSONSuccess(poAppController.initTransaction(), "Initialize Transaction")) {
                            closeScreen(apMainAnchor);
                        }

                        Platform.runLater(() -> {

                            poAppController.setTransactionStatus("01");
                            poAppController.getMaster().setIndustryId(psIndustryID);
                            poAppController.setIndustryID(psIndustryID);
                            poAppController.setCompanyID(psCompanyID);
                            poAppController.setCategoryID(psCategoryID);
                            
                            clearAllInputs();
                            btnRetrieve.fire();
                        });
                        pnEditMode = poAppController.getEditMode();
                        break;
                    }
                    break;

                case "btnPrint":
                    printCancellation();
                    break;
                case "btnHistory":
                    if (pnEditMode != EditMode.READY && pnEditMode != EditMode.UPDATE) {
                            ShowMessageFX.Warning("No transaction status history to load!", psFormName, null);
                            return;
                    }

                    try {
                        poAppController.ShowStatusHistory();
                    } catch (NullPointerException npe) {
                        Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(npe), npe);
                        ShowMessageFX.Error("No transaction status history to load!", psFormName, null);
                    } catch (Exception ex) {
                        Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
                        ShowMessageFX.Error(MiscUtil.getException(ex), psFormName, null);
                    }
                    break;
                    
                case "btnTag":
                    if (btnTag.getText().toLowerCase().contains("untag")) {
                        untagDetailAll();
                    } else {
                        tagDetailAll();
                    }
                    reloadTableDetail();
                    loadSelectedTransactionDetail(pnTransactionDetail);
                    break;
                case "btnRetrieve":

                    if (lastFocusedControl == null) {
                        loadTransactionList("a.sTransNox", tfSearchTransaction.getText() != null ? tfSearchTransaction.getText() : "");
                        reloadTablePurchase();

                        return;
                    }
                    switch (lastFocusedControl.getId()) {
                        case "tfSearchTransaction":
                            loadTransactionList("a.sTransNox", tfSearchTransaction.getText() != null ? tfSearchTransaction.getText() : "");
                            reloadTablePurchase();
                            break;
                        case "tfSearchSupplier":
                            loadTransactionList("b.sCompnyNm", tfSearchSupplier.getText() != null ? tfSearchSupplier.getText() : "");
                            reloadTablePurchase();
                            break;
                        case "tfSearchReferNo":
                            loadTransactionList("c.sReferNox", tfSearchReferNo.getText() != null ? tfSearchReferNo.getText() : "");
                            reloadTablePurchase();
                            break;
                        default:
                            loadTransactionList("a.sTransNox", tfSearchTransaction.getText() != null ? tfSearchTransaction.getText() : "");
                            reloadTablePurchase();

                            break;
                    }
                    break;
                case "btnClose":
                    if (ShowMessageFX.YesNo("Are you sure you want to close this form?", psFormName, null)) {
                        closeScreen(apMainAnchor);
                    }
            }

            initButtonDisplay(poAppController.getEditMode());

        } catch (Exception e) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, e);
            poLogWrapper.severe(psFormName + " :" + e.getMessage());
            if (Platform.isFxApplicationThread()) {
                ShowMessageFX.Warning(MiscUtil.getException(e), psFormName, null);
            } else {
                Platform.runLater(() -> ShowMessageFX.Warning(MiscUtil.getException(e), psFormName, null));
            }
        }
    }

    private final ChangeListener<? super Boolean> txtField_Focus = (o, ov, nv) -> {
        TextField loTextField = (TextField) ((ReadOnlyBooleanPropertyBase) o).getBean();
        String lsTextFieldID = loTextField.getId();
        String lsValue = loTextField.getText();
        try {
            if (lsValue == null) {
                return;
            }

            if (!nv) {
                /*Lost Focus*/
                switch (lsTextFieldID) {
                    case "tfQuantity":
                        if (poAppController.getDetail(pnTransactionDetail).getStockId() == null
                                || poAppController.getDetail(pnTransactionDetail).getStockId().isEmpty()) {
                            if (Double.parseDouble(tfQuantity.getText()) > 0.0) {
                                tfQuantity.setText("0.00");
                                loTextField.requestFocus();
                                ShowMessageFX.Information("Unable to set quantity! No Stock Invetory Detected", psFormName, null);
                            }
                            return;
                        }
                        double lnCancelledQty;
                        try {
                            lnCancelledQty = Double.parseDouble(lsValue);
                        } catch (NumberFormatException e) {
                            lnCancelledQty = 0.0; // default if parsing fails
                            poAppController.getDetail(pnTransactionDetail).setQuantity(lnCancelledQty);
                            reloadTableDetail();
                            loadSelectedTransactionDetail(pnTransactionDetail);
                            loTextField.requestFocus();
                        }
                        if (lnCancelledQty < 0.00) {
                            return;
                        }

                        double lnOrder = Double.valueOf(String.valueOf(poAppController.getDetail(pnTransactionDetail).PurchaseOrderDetail().getQuantity()));
                        double lnServed = Double.valueOf(String.valueOf(poAppController.getDetail(pnTransactionDetail).PurchaseOrderDetail().getReceivedQuantity()));
                        double lnprevCancelled = Double.valueOf(String.valueOf(poAppController.getDetail(pnTransactionDetail).PurchaseOrderDetail().getCancelledQuantity()));

                        if ((lnCancelledQty
                                + lnprevCancelled + lnServed)
                                > lnOrder) {

                            lnCancelledQty = lnOrder - (lnprevCancelled + lnServed);
                            ShowMessageFX.Information("Cancelled Quantity exceed Order Qty Detected", psFormName, null);
                            loTextField.setText(String.valueOf(lnCancelledQty));
                        }

                        poAppController.getDetail(pnTransactionDetail).setQuantity(lnCancelledQty);

                        reloadTableDetail();
                        loadSelectedTransactionDetail(pnTransactionDetail);
                        break;

                }
            } else {
                loTextField.selectAll();
            }
        } catch (SQLException | GuanzonException | CloneNotSupportedException ex) {
            poLogWrapper.severe(psFormName + " :" + ex.getMessage());
            if (Platform.isFxApplicationThread()) {
                ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null);
            } else {
                Platform.runLater(() -> ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null));
            }
        }
    };

    private boolean isAllTag() throws SQLException, GuanzonException, GuanzonException {

        for (int lnRow = 1; lnRow <= poAppController.getDetailCount(); lnRow++) {
            if (poAppController.getDetail(lnRow).getOrderNo() == null || poAppController.getDetail(lnRow).getOrderNo().isEmpty()) {
                continue;
            }
            double lnOrder = Double.valueOf(String.valueOf(poAppController.getDetail(lnRow).PurchaseOrderDetail().getQuantity()));
            double lnServed = Double.valueOf(String.valueOf(poAppController.getDetail(lnRow).PurchaseOrderDetail().getReceivedQuantity()));
            double lnprevCancelled = Double.valueOf(String.valueOf(poAppController.getDetail(lnRow).PurchaseOrderDetail().getCancelledQuantity()));
            double lnCancelled = poAppController.getDetail(lnRow).getQuantity();

            if (lnOrder != lnServed + lnprevCancelled + lnCancelled) {
                return false;
            }
        }
        return true;
    }
    private final ChangeListener<? super Boolean> txtArea_Focus = (o, ov, nv) -> {
        TextArea loTextField = (TextArea) ((ReadOnlyBooleanPropertyBase) o).getBean();
        String lsTextFieldID = loTextField.getId();
        String lsValue = loTextField.getText();
        if (lsValue == null) {
            return;
        }

        if (!nv) {
            /*Lost Focus*/
            switch (lsTextFieldID) {

                case "taRemarks":
                    poAppController.getMaster().setRemarks(lsValue);
                    loadTransactionMaster();

                    break;

            }
        } else {
            loTextField.selectAll();
        }

    };

    private void txtArea_KeyPressed(KeyEvent event) {
        TextArea loTxtField = (TextArea) event.getSource();
        String txtFieldID = ((TextArea) event.getSource()).getId();
        String lsValue = "";
        if (loTxtField.getText() == null) {
            lsValue = "";
        } else {
            lsValue = loTxtField.getText();
        }
        try {
            if (null != event.getCode()) {
                switch (event.getCode()) {
                    case TAB:
                    case ENTER:
                    case UP:
                        CommonUtils.SetPreviousFocus((TextField) event.getSource());
                        return;
                    case DOWN:
                        CommonUtils.SetNextFocus(loTxtField);
                        return;

                }
            }
        } catch (Exception ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex);
            poLogWrapper.severe(psFormName + " :" + ex.getMessage());
            if (Platform.isFxApplicationThread()) {
                ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null);
            } else {
                Platform.runLater(() -> ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null));
            }
        }
    }

    private void txtField_KeyPressed(KeyEvent event) {
        TextField loTxtField = (TextField) event.getSource();
        String txtFieldID = ((TextField) event.getSource()).getId();
        String lsValue = "";
        if (loTxtField.getText() == null) {
            lsValue = "";
        } else {
            lsValue = loTxtField.getText();
        }
        try {
            if (null != event.getCode()) {
                switch (event.getCode()) {
                    case TAB:
                    case ENTER:
                    case F3:
                        switch (txtFieldID) {
                            case "tfSearchTransaction":
                                if (!tfTransactionNo.getText().isEmpty()) {
                                    if (ShowMessageFX.OkayCancel(null, "Search Transaction! by Transaction", "Are you sure you want to replace loaded Transaction?") == false) {
                                        return;
                                    }
                                }
                                if (!isJSONSuccess(poAppController.searchTransaction(tfSearchTransaction.getText(), true, true),
                                        "Initialize Search Source No! ")) {
                                    return;
                                }

                                getLoadedTransaction();
                                initButtonDisplay(poAppController.getEditMode());
                                break;
                            case "tfSearchSupplier":
                                if (!tfTransactionNo.getText().isEmpty()) {
                                    if (ShowMessageFX.OkayCancel(null, "Search Transaction! by Supplier", "Are you sure you want to replace loaded Transaction?") == false) {
                                        return;
                                    }
                                }
                                if (!isJSONSuccess(poAppController.searchTransaction(tfSearchSupplier.getText(), false, false),
                                        "Initialize Search Transaction! ")) {
                                    return;
                                }

                                getLoadedTransaction();
                                initButtonDisplay(poAppController.getEditMode());
                                break;
                            case "tfSearchReferNo":
                                if (!tfTransactionNo.getText().isEmpty()) {
                                    if (ShowMessageFX.OkayCancel(null, "Search Transaction! by Reference", "Are you sure you want to replace loaded Transaction?") == false) {
                                        return;
                                    }
                                }
                                if (!isJSONSuccess(poAppController.searchTransaction(tfSearchReferNo.getText(), true, false),
                                        "Initialize Search Transaction! ")) {
                                    return;
                                }

                                getLoadedTransaction();
                                initButtonDisplay(poAppController.getEditMode());
                                break;
                            case "tfReferenceNo":
                                if (!isJSONSuccess(poAppController.searchTransactionOrder(tfReferenceNo.getText().trim(), true, false),
                                        "Initialize Search Reference! ")) {
                                    return;
                                }
                                loadTransactionMaster();
                                break;
                            case "tfBarcode":
                                if (!isJSONSuccess(poAppController.searchDetailByPO(pnTransactionDetail, tfBarcode.getText().trim(), true),
                                        "Initialize Search Department! ")) {
                                    return;
                                }
                                loadTransactionMaster();
                                break;
                            case "tfDescription":
                                if (!isJSONSuccess(poAppController.searchDetailByPO(pnTransactionDetail, tfDescription.getText(), false),
                                        "Initialize Search Check! ")) {
                                    return;
                                }
                                reloadTableDetail();
                                loadSelectedTransactionDetail(pnTransactionDetail);
                                break;
                        }
                    case UP:
                        CommonUtils.SetPreviousFocus((TextField) event.getSource());
                        return;
                    case DOWN:
                        CommonUtils.SetNextFocus(loTxtField);
                        return;

                }
            }
        } catch (CloneNotSupportedException | SQLException | GuanzonException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex);
            poLogWrapper.severe(psFormName + " :" + ex.getMessage());
            if (Platform.isFxApplicationThread()) {
                ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null);
            } else {
                Platform.runLater(() -> ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null));
            }
        }
    }

    private void loadTransactionList(String fsColumn, String fsValue) {
        StackPane overlay = getOverlayProgress(apTransaction);
        ProgressIndicator pi = (ProgressIndicator) overlay.getChildren().get(0);
        overlay.setVisible(true);
        pi.setVisible(true);

        Task<ObservableList<Model_PO_Cancellation_Master>> loadPurchaseCancel = new Task<ObservableList<Model_PO_Cancellation_Master>>() {
            @Override
            protected ObservableList<Model_PO_Cancellation_Master> call() throws Exception {
                if (!isJSONSuccess(poAppController.loadTransactionListConfirmation(fsValue, fsColumn),
                        "Initialize : Load of Transaction List")) {
                    return null;
                }

                List<Model_PO_Cancellation_Master> rawList = poAppController.getMasterList();
                return FXCollections.observableArrayList(new ArrayList<>(rawList));
            }

            @Override
            protected void succeeded() {
                reloadTablePurchase();
                overlay.setVisible(false);
                pi.setVisible(false);
            }

            @Override
            protected void failed() {
                overlay.setVisible(false);
                pi.setVisible(false);
                Throwable ex = getException();
                Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex);
                poLogWrapper.severe(psFormName + " : " + ex.getMessage());
            }

            @Override
            protected void cancelled() {
                overlay.setVisible(false);
                pi.setVisible(false);
            }
        };
        Platform.runLater(loadPurchaseCancel); //integsys ran it in a background thread, which raced with the screen on the same models
    }

    private void loadTransactionMaster() {
        try {
            ScreenFooter.showCompany(lblSource, poApp, psCompanyID);
            lblStatus.setText(POCancellationStatus.STATUS.get(Integer.parseInt(poAppController.getMaster().getTransactionStatus())) == null ? "STATUS"
                    : POCancellationStatus.STATUS.get(Integer.parseInt(poAppController.getMaster().getTransactionStatus())));

            tfTransactionNo.setText(poAppController.getMaster().getTransactionNo());
            dpTransactionDate.setValue(ParseDate(poAppController.getMaster().getTransactionDate()));
            dpReferenceDate.setValue(ParseDate(poAppController.getMaster().PurchaseOrderMaster().getTransactionDate()));
            tfReferenceNo.setText(poAppController.getMaster().PurchaseOrderMaster().getReference());
            tfSupplier.setText(poAppController.getMaster().PurchaseOrderMaster().Supplier().getCompanyName());
            tfDestination.setText(poAppController.getMaster().PurchaseOrderMaster().Branch().getBranchName());
            taRemarks.setText(String.valueOf(poAppController.getMaster().getRemarks()));
            tfTransactionAmount.setText(CommonUtils.NumberFormat(poAppController.getMaster().PurchaseOrderMaster().getTranTotal(), "###,##0.0000"));
            tfCancelAmount.setText(CommonUtils.NumberFormat(poAppController.getMaster().getTransactionTotal(), "###,##0.0000"));

            if (poAppController.getMaster().getTransactionStatus().equals(POCancellationStatus.CONFIRMED)) {
                btnVoid.setText("Cancel");
            } else {
                btnVoid.setText("Void");
            }
        } catch (SQLException | GuanzonException e) {
            poLogWrapper.severe(psFormName, e.getMessage());

            if (Platform.isFxApplicationThread()) {
                ShowMessageFX.Warning(MiscUtil.getException(e), psFormName, null);
            } else {
                Platform.runLater(() -> ShowMessageFX.Warning(MiscUtil.getException(e), psFormName, null));
            }
        }
    }

    private void loadSelectedTransactionDetail(int fnRow) throws SQLException, GuanzonException, CloneNotSupportedException {

        int tblIndex = fnRow - 1;
        tfBarcode.setText(tblColDetailBarcode.getCellData(tblIndex));
        tfDescription.setText(tblColDetailDescription.getCellData(tblIndex));
        tfOrderQty.setText(tblColDetailOrderQty.getCellData(tblIndex));
        tfQuantity.setText(tblColDetailCancelQty.getCellData(tblIndex));
        tfCost.setText(tblColDetailCost.getCellData(tblIndex));

        Model_Inventory loDetailInventory = poAppController.getDetail(fnRow).Inventory();
        Model_Inv_Master loDetailInventoryMaster = poAppController.getDetail(fnRow).InventoryMaster();
        Model_PO_Detail loDetailPurchase = poAppController.getDetail(fnRow).PurchaseOrderDetail();
        tfCanceledQty.setText(CommonUtils.NumberFormat(loDetailPurchase.getCancelledQuantity(), "###,###,##0.00"));
        tfBrand.setText(loDetailInventory.Brand().getDescription());
        tfModel.setText(loDetailInventory.Model().getDescription());
        tfColor.setText(loDetailInventory.Model().getDescription());
        tfCategory.setText(loDetailInventory.Category().getDescription());
        tfInventoryType.setText(loDetailInventory.InventoryType().getDescription());
        tfMeasure.setText(loDetailInventory.Measure().getDescription());
        tfClass.setText(loDetailInventoryMaster.getInventoryClassification());
//        tfAMC.setText(String.valueOf(loDetailInventoryMaster.getAverageMonthlySales()));
        tfServedQty.setText(CommonUtils.NumberFormat(loDetailPurchase.getReceivedQuantity(), "###,###,##0.00"));
        recomputeTotal();

        if (isAllTag()) {
            btnTag.setText("Untag All");
        } else {
            btnTag.setText("Tag All");
        }
    }

    private void tagDetailAll() throws SQLException, GuanzonException {
        for (int lnRow = 1; lnRow <= poAppController.getDetailCount(); lnRow++) {
            if (poAppController.getDetail(lnRow).getOrderNo() == null || poAppController.getDetail(lnRow).getOrderNo().isEmpty()) {
                continue;
            }
            double lnOrder = Double.valueOf(String.valueOf(poAppController.getDetail(lnRow).PurchaseOrderDetail().getQuantity()));
            double lnServed = Double.valueOf(String.valueOf(poAppController.getDetail(lnRow).PurchaseOrderDetail().getReceivedQuantity()));
            double lnprevCancelled = Double.valueOf(String.valueOf(poAppController.getDetail(lnRow).PurchaseOrderDetail().getCancelledQuantity()));

            poAppController.getDetail(lnRow).setQuantity(lnOrder - (lnServed + lnprevCancelled));
        }
        if (isAllTag()) {
            btnTag.setText("Untag All");
        } else {
            btnTag.setText("Tag All");
        }

    }

    private void untagDetailAll() throws SQLException, GuanzonException {
        for (int lnRow = 1; lnRow <= poAppController.getDetailCount(); lnRow++) {
            if (poAppController.getDetail(lnRow).getOrderNo() == null || poAppController.getDetail(lnRow).getOrderNo().isEmpty()) {
                continue;
            }
            poAppController.getDetail(lnRow).setQuantity(0.0d);
        }

        if (isAllTag()) {
            btnTag.setText("Untag All");
        } else {
            btnTag.setText("Tag All");
        }

    }

    private void recomputeTotal() throws SQLException, GuanzonException {
        double lnTotal = 0.00;
        for (int lnCtr = 1; lnCtr <= poAppController.getDetailCount(); lnCtr++) {
            if (poAppController.getDetail(lnCtr).getOrderNo() == null || poAppController.getDetail(lnCtr).getOrderNo().isEmpty()) {
                continue;
            }
            lnTotal = lnTotal + (poAppController.getDetail(lnCtr).getUnitPrice() * poAppController.getDetail(lnCtr).getQuantity());
        }
        poAppController.getMaster().setTransactionTotal(lnTotal);
        tfTransactionAmount.setText(CommonUtils.NumberFormat(poAppController.getMaster().PurchaseOrderMaster().getTranTotal(), "###,##0.0000"));
        tfCancelAmount.setText(CommonUtils.NumberFormat(poAppController.getMaster().getTransactionTotal(), "###,##0.0000"));
    }

    private void initControlEvents() {
        List<Control> laControls = getAllSupportedControls();

        for (Control loControl : laControls) {
            //add more if required
            if (loControl instanceof TextField) {
                TextField loControlField = (TextField) loControl;
                controllerFocusTracker(loControlField);
                loControlField.setOnKeyPressed(this::txtField_KeyPressed);
                loControlField.focusedProperty().addListener(txtField_Focus);
            } else if (loControl instanceof TextArea) {
                TextArea loControlField = (TextArea) loControl;
                controllerFocusTracker(loControlField);
                loControlField.setOnKeyPressed(this::txtArea_KeyPressed);
                loControlField.focusedProperty().addListener(txtArea_Focus);
            } else if (loControl instanceof TableView) {
                TableView loControlField = (TableView) loControl;
                controllerFocusTracker(loControlField);
            } else if (loControl instanceof ComboBox) {
                ComboBox loControlField = (ComboBox) loControl;
                controllerFocusTracker(loControlField);
            }
        }

        pgTransaction.setPageFactory(this::pageTransaction);
        clearAllInputs();
    }

    private void controllerFocusTracker(Control control) {
        control.focusedProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal) {
                lastFocusedControl = control;
            }
        });
    }

    private void clearAllInputs() {

        List<Control> laControls = getAllSupportedControls();

        for (Control loControl : laControls) {
            if (loControl instanceof TextField) {
                ((TextField) loControl).clear();
            } else if (loControl instanceof TextArea) {
                ((TextArea) loControl).clear();
            } else if (loControl instanceof TableView) {
                TableView<?> table = (TableView<?>) loControl;
                Object items = table.getItems();

                if (items != null) {
                    // Handle FilteredList or SortedList safely
                    if (items instanceof FilteredList) {
                        paPurchaseCancel.clear(); // ✅ Clear the filtered data basedata

                    } else if (items instanceof SortedList) {
                        paPurchaseCancel.clear(); //✅ Clear the sorteed  basedata

                    } else if (items instanceof ObservableList) {
                        ((ObservableList<?>) items).clear(); // ✅ Normal ObservableList
                    }

                    table.refresh(); // Update UI
                }

            } else if (loControl instanceof DatePicker) {
                ((DatePicker) loControl).setValue(null);
            } else if (loControl instanceof ComboBox) {
                ((ComboBox) loControl).setItems(null);
            }
        }
        pnEditMode = poAppController.getEditMode();
        initButtonDisplay(poAppController.getEditMode());

    }

    private void initButtonDisplay(int fnEditMode) {
        boolean lbShow = (fnEditMode == EditMode.ADDNEW || fnEditMode == EditMode.UPDATE);
        boolean lbShow2 = (fnEditMode == EditMode.ADDNEW || fnEditMode == EditMode.UPDATE || fnEditMode == EditMode.READY);

        // Always show these buttons
        initButtonControls(true, "btnRetrieve", "btnHistory", "btnClose");

        // Show-only based on mode
        initButtonControls(lbShow, "btnSearch", "btnSave", "btnTag", "btnCancel");
        initButtonControls(!lbShow, "btnBrowse", "btnConfirm", "btnVoid", "btnUpdate");

        apMaster.setDisable(!lbShow);
        apDetail.setDisable(!lbShow);

        //WI-0024 (PC-BR-032): the Attachments tab follows the loaded cancellation
        if (poAttachmentsPane != null) {
            poAttachmentsPane.refresh(lbShow2);
        }
    }

    /** WI-0024 slice 4 (PC-BR-030, PC-FR-018): prints the loaded cancellation as saved, at any status. */
    private void printCancellation() {
        if (poAppController.getEditMode() != EditMode.READY) {
            ShowMessageFX.Warning(null, psFormName, "Please load a cancellation first.");
            return;
        }
        try {
            net.sf.jasperreports.engine.JasperPrint loPrint = ph.com.guanzongroup.cas.po.controller.POCancellationPrint
                    .load(poApp, poAppController.getMaster().getTransactionNo()).fill();
            javax.swing.SwingUtilities.invokeLater(() -> net.sf.jasperreports.view.JasperViewer.viewReport(loPrint, false));
        } catch (SQLException | net.sf.jasperreports.engine.JRException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
            ShowMessageFX.Error(MiscUtil.getException(ex), psFormName, null);
        }
    }

    private void initButtonControls(boolean visible, String... buttonFxIdsToShow) {
        Set<String> showOnly = new HashSet<>(Arrays.asList(buttonFxIdsToShow));

        for (Field loField : getClass().getDeclaredFields()) {
            loField.setAccessible(true);
            String fieldName = loField.getName(); // fx:id

            // Only touch the buttons listed
            if (!showOnly.contains(fieldName)) {
                continue;
            }
            try {
                Object value = loField.get(this);
                if (value instanceof Button) {
                    Button loButton = (Button) value;
                    loButton.setVisible(visible);
                    loButton.setManaged(visible);
                }
            } catch (IllegalAccessException ex) {
                Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex);
                poLogWrapper.severe(psFormName + " :" + ex.getMessage());

                if (Platform.isFxApplicationThread()) {
                    ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null);
                } else {
                    Platform.runLater(() -> ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null));
                }
            }
        }
    }

    private void initializeTableDetail() {
        if (paTransactionDetail == null) {
            paTransactionDetail = FXCollections.observableArrayList();

            tblViewDetails.setItems(paTransactionDetail);

            tblColDetailOrderQty.setStyle("-fx-alignment: CENTER-RIGHT; -fx-padding: 0 5 0 0;");
            POCancellationLineColumns.bind(tblColDetailReceivedQty, tblColDetailPOCancelQty, tblColDetailOutstandingQty);
            tblColDetailCancelQty.setStyle("-fx-alignment: CENTER-RIGHT; -fx-padding: 0 5 0 0;");
            tblColDetailCost.setStyle("-fx-alignment: CENTER-RIGHT; -fx-padding: 0 5 0 0;");
            tblColDetailTotal.setStyle("-fx-alignment: CENTER-RIGHT; -fx-padding: 0 5 0 0;");

            tblColDetailNo.setCellValueFactory((loModel) -> {
                int index = tblViewDetails.getItems().indexOf(loModel.getValue()) + 1;
                return new SimpleStringProperty(String.valueOf(index));
            });

            tblColDetailBarcode.setCellValueFactory((loModel) -> {
                try {
                    return new SimpleStringProperty(loModel.getValue().Inventory().getBarCode());
                } catch (SQLException | GuanzonException e) {
                    poLogWrapper.severe(psFormName, e.getMessage());
                    return new SimpleStringProperty("");
                }
            });

            tblColDetailDescription.setCellValueFactory((loModel) -> {
                try {
                    return new SimpleStringProperty(loModel.getValue().Inventory().getDescription());
                } catch (SQLException | GuanzonException e) {
                    poLogWrapper.severe(psFormName, e.getMessage());
                    return new SimpleStringProperty("");
                }
            });
            tblColDetailOrderQty.setCellValueFactory((loModel) -> {
                try {
                    return new SimpleStringProperty(CommonUtils.NumberFormat(loModel.getValue().PurchaseOrderDetail().getQuantity(), "###,##0.00"));
                } catch (SQLException | GuanzonException e) {
                    poLogWrapper.severe(psFormName, e.getMessage());
                    return new SimpleStringProperty("0.00");
                }
            });
            tblColDetailCancelQty.setCellValueFactory((loModel) -> {
                return new SimpleStringProperty(CommonUtils.NumberFormat(loModel.getValue().getQuantity(), "###,##0.00"));
            });

            tblColDetailCost.setCellValueFactory((loModel) -> {
                return new SimpleStringProperty(CommonUtils.NumberFormat(loModel.getValue().getUnitPrice(), "###,##0.0000"));
            });
            tblColDetailTotal.setCellValueFactory((loModel) -> {
                return new SimpleStringProperty(CommonUtils.NumberFormat(loModel.getValue().getUnitPrice() * loModel.getValue().getQuantity(), "###,##0.0000"));
            });

        }
    }

    private void reloadTableDetail() {
        List<Model_PO_Cancellation_Detail> rawDetail = poAppController.getDetailList();
        paTransactionDetail.setAll(rawDetail);

        // Restore or select last row
        int indexToSelect = (pnTransactionDetail >= 1 && pnTransactionDetail < paTransactionDetail.size())
                ? pnTransactionDetail - 1
                : paTransactionDetail.size() - 1;

        tblViewDetails.getSelectionModel().select(indexToSelect);

        pnTransactionDetail = tblViewDetails.getSelectionModel().getSelectedIndex() + 1; // Not focusedIndex
        tblViewDetails.refresh();
    }

    private void initializeTablePurchase() {
        if (paPurchaseCancel == null) {
            paPurchaseCancel = FXCollections.observableArrayList();

//            tblTransaction.setItems(laPurchaseOrder);
            tblColNo.setCellValueFactory(loModel -> {
                int index = tblTransaction.getItems().indexOf(loModel.getValue()) + 1;
                return new SimpleStringProperty(String.valueOf(index));
            });
            tblColTransactionNo.setCellValueFactory(loModel -> {
                return new SimpleStringProperty(String.valueOf(loModel.getValue().getTransactionNo()));
            });
            tblColDate.setCellValueFactory(loModel -> {
                return new SimpleStringProperty(String.valueOf(loModel.getValue().getTransactionDate()));
            });
            tblColReference.setCellValueFactory((loModel) -> {
                try {
                    return new SimpleStringProperty(String.valueOf(loModel.getValue().PurchaseOrderMaster().getReference()));
                } catch (SQLException | GuanzonException e) {
                    poLogWrapper.severe(psFormName, e.getMessage());
                    return new SimpleStringProperty("");
                }
            });
            tblColItems.setCellValueFactory((loModel) -> {
                return new SimpleStringProperty(String.valueOf(loModel.getValue().getEntryNo()));
            });

            filteredPurchaseCancel = new FilteredList<>(paPurchaseCancel, b -> true);
            autoSearch(tfSearchTransaction);
            autoSearch(tfSearchSupplier);
            autoSearch(tfSearchReferNo);

            // 3. Wrap the FilteredList in a SortedList. 
            SortedList<Model_PO_Cancellation_Master> sortedData = new SortedList<>(filteredPurchaseCancel);

            // 4. Bind the SortedList comparator to the TableView comparator.
            // 	  Otherwise, sorting the TableView would have no effect.
            sortedData.comparatorProperty().bind(tblTransaction.comparatorProperty());
            tblTransaction.setItems(sortedData);
            // 5. Add sorted (and filtered) data to the table.
        //integsys used the internal TableHeaderRow to stop column dragging
        JFXUtil.keepColumnOrder(tblTransaction);
        }
    }

    private void reloadTablePurchase() {
        List<Model_PO_Cancellation_Master> rawDetail = poAppController.getMasterList();
        paPurchaseCancel.setAll(rawDetail);
        // Restore or select last row
        int indexToSelect = (pnSelectMaster >= 1 && pnSelectMaster < paPurchaseCancel.size())
                ? pnSelectMaster
                : paPurchaseCancel.size();
        loadPageTranasction();
        tblTransaction.getSelectionModel().select(indexToSelect);

        pnSelectMaster = tblTransaction.getSelectionModel().getSelectedIndex(); // Not focusedIndex
        tblTransaction.refresh();
    }

    private Node pageTransaction(int pageIndex) {
        int fromIndex = pageIndex * ROWS_PER_PAGE;
        int toIndex = Math.min(fromIndex + ROWS_PER_PAGE, paPurchaseCancel.size());
        tblTransaction.setItems(FXCollections.observableArrayList(paPurchaseCancel.subList(fromIndex, toIndex)));
        return tblTransaction;
    }

    private void autoSearch(TextField txtField) {
        String lsTxtFieldID = txtField.getId();
        boolean fsCode = true;

        txtField.textProperty().addListener((observable, oldValue, newValue) -> {
            filteredPurchaseCancel.setPredicate(master -> {
                // If filter text is empty, display all persons.
                if (newValue == null || newValue.isEmpty()) {
                    return true;
                }
                // Compare order no. and last name of every person with filter text.
                String lowerCaseFilter = newValue.toLowerCase();
                try {
                    switch (lsTxtFieldID) {
                        case "tfSearchTransaction":
                            return (master.getTransactionNo().toLowerCase().contains(lowerCaseFilter)); // Does not match.

                        case "tfSearchSupplier": {

                            return (master.PurchaseOrderMaster().Supplier().getCompanyName().toLowerCase().contains(lowerCaseFilter)); // Does not match.

                        }

                        case "tfSearchReferNo":
                            return (master.PurchaseOrderMaster().getReference().toLowerCase().contains(lowerCaseFilter)); // Does not match.   

                        default:
                            return true;

                    }
                } catch (SQLException | GuanzonException ex) {

                    poLogWrapper.severe(psFormName + " :" + ex.getMessage());

                    if (Platform.isFxApplicationThread()) {
                        ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null);
                    } else {
                        Platform.runLater(() -> ShowMessageFX.Warning(MiscUtil.getException(ex), psFormName, null));
                    }
                    return true;
                }
            });

            changePageTransactionView(0, ROWS_PER_PAGE);
        }
        );

        loadPageTranasction();
    }

    private void loadPageTranasction() {
        int totalPage = (int) (Math.ceil(paPurchaseCancel.size() * 1.0 / ROWS_PER_PAGE));
        pgTransaction.setPageCount(totalPage);
        pgTransaction.setCurrentPageIndex(0);
        changePageTransactionView(0, ROWS_PER_PAGE);
        pgTransaction.currentPageIndexProperty().addListener(
                (observable, oldValue, newValue) -> changePageTransactionView(newValue.intValue(), ROWS_PER_PAGE));

    }

    private void changePageTransactionView(int index, int limit) {
        int fromIndex = index * limit;
        int toIndex = Math.min(fromIndex + limit, paPurchaseCancel.size());

        int minIndex = Math.min(toIndex, filteredPurchaseCancel.size());
        SortedList<Model_PO_Cancellation_Master> sortedData = new SortedList<>(
                FXCollections.observableArrayList(filteredPurchaseCancel.subList(Math.min(fromIndex, minIndex), minIndex)));
        sortedData.comparatorProperty().bind(tblTransaction.comparatorProperty());
        tblTransaction.setItems(sortedData);
    }

    private void getLoadedTransaction() throws SQLException, GuanzonException, CloneNotSupportedException {
//        clearAllInputs();
        loadTransactionMaster();
        reloadTableDetail();
        reloadTablePurchase();
        loadSelectedTransactionDetail(pnTransactionDetail);
    }

    private boolean isJSONSuccess(JSONObject loJSON, String fsModule) {
        String result = (String) loJSON.get("result");
        String message = (String) loJSON.get("message");


        if ("error".equalsIgnoreCase(result)) {
            poLogWrapper.severe(psFormName + " : " + message);
            if (message != null && !message.trim().isEmpty()) {
                if (Platform.isFxApplicationThread()) {
                    ShowMessageFX.Warning(null, psFormName, fsModule + ": " + message);
                } else {
                    Platform.runLater(() -> ShowMessageFX.Warning(null, psFormName, fsModule + ": " + message));
                }
            }
            return false;
        }

        if ("success".equalsIgnoreCase(result)) {
            if (message != null && !message.trim().isEmpty()) {
                if (Platform.isFxApplicationThread()) {
                    ShowMessageFX.Information(null, psFormName, fsModule + ": " + message);
                } else {
                    Platform.runLater(() -> ShowMessageFX.Information(null, psFormName, fsModule + ": " + message));
                }
            }
            poLogWrapper.info(psFormName + " : Success on " + fsModule);
            return true;
        }

        // Unknown or null result
        poLogWrapper.warning(psFormName + " : Unrecognized result: " + result);
        return false;
    }

    private LocalDate ParseDate(Date date) {
        if (date == null) {
            return null;
        }
        Date loDate = new java.util.Date(date.getTime());
        return loDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private StackPane getOverlayProgress(AnchorPane foAnchorPane) {
        ProgressIndicator localIndicator = null;
        StackPane localOverlay = null;

        // Check if overlay already exists
        for (Node node : foAnchorPane.getChildren()) {
            if (node instanceof StackPane) {
                StackPane stack = (StackPane) node;
                for (Node child : stack.getChildren()) {
                    if (child instanceof ProgressIndicator) {
                        localIndicator = (ProgressIndicator) child;
                        localOverlay = stack;
                        break;
                    }
                }
            }
        }

        if (localIndicator == null) {
            localIndicator = new ProgressIndicator();
            localIndicator.setMaxSize(50, 50);
            localIndicator.setVisible(false);
            localIndicator.setStyle("-fx-progress-color: orange;");
        }

        if (localOverlay == null) {
            localOverlay = new StackPane();
            localOverlay.setPickOnBounds(false); // Let clicks through
            localOverlay.getChildren().add(localIndicator);

            AnchorPane.setTopAnchor(localOverlay, 0.0);
            AnchorPane.setBottomAnchor(localOverlay, 0.0);
            AnchorPane.setLeftAnchor(localOverlay, 0.0);
            AnchorPane.setRightAnchor(localOverlay, 0.0);

            foAnchorPane.getChildren().add(localOverlay);
        }

        return localOverlay;
    }

    private List<Control> getAllSupportedControls() {
        List<Control> controls = new ArrayList<>();
        for (Field field : getClass().getDeclaredFields()) {
            field.setAccessible(true);
            try {
                Object value = field.get(this);
                if (value instanceof TextField
                        || value instanceof TextArea
                        || value instanceof Button
                        || value instanceof TableView
                        || value instanceof DatePicker
                        || value instanceof ComboBox) {
                    controls.add((Control) value);
                }
            } catch (IllegalAccessException e) {
                Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, e);
                poLogWrapper.severe(psFormName + " :" + e.getMessage());

                if (Platform.isFxApplicationThread()) {
                    ShowMessageFX.Warning(MiscUtil.getException(e), psFormName, null);
                } else {
                    Platform.runLater(() -> ShowMessageFX.Warning(MiscUtil.getException(e), psFormName, null));
                }
            }
        }
        return controls;
    }
}
