/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/javafx/FXMLController.java to edit this template
 */
package ph.com.guanzongroup.cas.po.ui;

import ph.com.guanzongroup.cas.po.ui.utility.ScreenShortcuts;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenFooter;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenAccess;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenSignals;
import ph.com.guanzongroup.cas.po.ui.model.ModelPurchaseOrder;
import ph.com.guanzongroup.cas.po.ui.model.ModelPurchaseOrderDetail;
import ph.com.guanzongroup.cas.po.ui.utility.CustomCommonUtil;
import java.net.URL;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanPropertyBase;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Pagination;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TablePosition;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import static javafx.scene.input.KeyCode.DOWN;
import static javafx.scene.input.KeyCode.ENTER;
import static javafx.scene.input.KeyCode.F3;
import static javafx.scene.input.KeyCode.TAB;
import static javafx.scene.input.KeyCode.UP;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import ph.com.guanzongroup.appdriver.agent.ShowDialogFX;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.base.CommonUtils;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.LogWrapper;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.appdriver.constant.EditMode;
import ph.com.guanzongroup.appdriver.constant.UserRight;
import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;
import ph.com.guanzongroup.cas.po.services.PurchaseOrderControllers;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStaticData;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.cas.po.ui.utility.JFXUtil;
import org.json.simple.parser.ParseException;

/**
 * Purchase Order approval screen for Mobile Phone (integsys
 * PurchaseOrder_ApprovalMP), with its own layout (PurchaseOrderMP_Approval.fxml).
 *
 * <p>
 * WI-0020 MP phase: each industry gets its own PO screens (project owner,
 * 2026-12-08; MP confirmed 2026-12-11). Started as a copy of {@link PurchaseOrder_ApprovalController}
 * with the Mobile Phone profile ({@link PurchaseOrderProfile#UNITS_BARCODE}:
 * barcode / description and Brand / Model, whole quantities, the units
 * print-out) and the bundle / promo information column (sAddlInfo,
 * PO-BR-030). Change it here when Mobile Phone needs to work differently.
 * The Mobile Phone rules are in the controller (PurchaseOrderMP), picked by
 * the industry (00).</p>
 */
public class PurchaseOrderMP_ApprovalController implements Initializable, ScreenInterface {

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
    private PurchaseOrderControllers poPurchasingController;
    private String psFormName = "Purchase Order Approval";
    private LogWrapper logWrapper;
    private JSONObject poJSON;

    private int pnEditMode;
    private int pnTblMainRow = -1;
    private int pnTblDetailRow = -1;
    private int pnTblMain_Page = 50;

    private String psIndustryID = "";
    private String psCompanyID = "";
    private String psCategoryID = "";
    private String psSupplierID = "";
    private String psReferID = "";
    private String psOldDate = "";

    private ObservableList<ModelPurchaseOrder> main_data = FXCollections.observableArrayList();
    private ObservableList<ModelPurchaseOrderDetail> detail_data = FXCollections.observableArrayList();

    @FXML
    private AnchorPane apBrowse, apButton;
    @FXML
    private AnchorPane AnchorMaster, AnchorDetails, AnchorMain;
    @FXML
    private Button btnUpdate, btnSave, btnCancel, btnApprove, btnReturn, btnVoid, btnPrint,
            btnRetrieve, btnTransHistory, btnClose, btnDisapprove;
    @FXML
    private Label lblTransactionStatus, lblSource;
    @FXML
    private TextField tfSearchSupplier, tfSearchReferenceNo;
    @FXML
    private TextField tfTransactionNo, tfSupplier, tfDestination, tfReferenceNo,
            tfTerm, tfDiscountRate, tfDiscountAmount, tfAdvancePRate, tfAdvancePAmount, tfTotalAmount, tfNetAmount;
    @FXML
    private TextField tfBarcode, tfDescription, tfBrand, tfModel, tfColor, tfCategory, tfInventoryType,
            tfMeasure, tfClass, tfAMC, tfROQ, tfRO, tfBO, tfQOH, tfCost, tfRequestQuantity, tfOrderQuantity;
    @FXML
    private CheckBox chkbAdvancePayment, chkbPreOwned;
    @FXML
    private Label lblBarcode, lblDescription, lblBrand, lblModel, lblCategory, lblMeasure, lblVariant;
    @FXML
    private TextField tfVariant;
    @FXML
    private TextArea taRemarks;
    @FXML
    private DatePicker dpTransactionDate, dpExpectedDlvrDate;
    @FXML
    private TableView<ModelPurchaseOrderDetail> tblVwOrderDetails;
    @FXML
    private TableColumn<ModelPurchaseOrderDetail, String> tblRowNoDetail, tblOrderNoDetail, tblBarcodeDetail,
            tblDescriptionDetail, tblCostDetail, tblROQDetail, tblRequestQuantityDetail, tblOrderQuantityDetail,
            tblTotalAmountDetail,
            tblAddlInfoDetail;
    /** Bundle / promo information of the line (sAddlInfo, PO-BR-030). */
    @FXML
    private Label lblAddlInfo;
    @FXML
    private TextField tfAddlInfo;
    @FXML
    private TableView<ModelPurchaseOrder> tblVwPurchaseOrder;
    @FXML
    private TableColumn<ModelPurchaseOrder, String> tblRowNo, tblTransactionNo, tblDate, tblSupplier;
    @FXML
    private Pagination pagination;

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
    /** Mobile Phone: barcode / description (industry items) and Brand / Model, whole quantities, the units print-out. */
    private final PurchaseOrderProfile poProfile = PurchaseOrderProfile.UNITS_BARCODE;


    @Override
    public void initialize(URL url, ResourceBundle rb) {
        //Enter in Remarks and the date fields goes to the next field (owner 2026-12-10)
        ScreenShortcuts.tabOutOf(taRemarks);
        ScreenShortcuts.enterMovesOn(dpTransactionDate, dpExpectedDlvrDate);
        //F10 approves, as F10 confirms on the Confirmation screens (PO user test MC-17)
        ScreenShortcuts.on(AnchorMain)
                .add(btnUpdate, "Shortcut+E")
                .add(btnSave, "Shortcut+S")
                .add(btnCancel, "Esc")
                .add(btnApprove, "F10")
                .add(btnPrint, "Shortcut+P")
                .add(btnRetrieve, "Shortcut+R");
        try {
            //the industry's controller (e.g. Motorcycle rules); General when it has none
            poPurchasingController = new PurchaseOrderControllers(poApp, logWrapper, psIndustryID);
            poPurchasingController.PurchaseOrderGeneral().setTransactionStatus(PurchaseOrderStatus.CONFIRMED);
            poJSON = new JSONObject();
            poPurchasingController.PurchaseOrderGeneral().setWithUI(true);
            poJSON = poPurchasingController.PurchaseOrderGeneral().InitTransaction();
            if (!"success".equals(poJSON.get("result"))) {
                ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
            }
            tblVwOrderDetails.addEventFilter(KeyEvent.KEY_PRESSED, this::tableKeyEvents);
            Platform.runLater((() -> {
//                psIndustryID = "";
                poPurchasingController.PurchaseOrderGeneral().Master().setIndustryID(psIndustryID);
                poPurchasingController.PurchaseOrderGeneral().Master().setCompanyID(psCompanyID);
                poPurchasingController.PurchaseOrderGeneral().Master().setCategoryCode(psCategoryID);
                loadRecordSearch();
            }));
            initAll();
        } catch (ExceptionInInitializerError ex) {
            Logger.getLogger(PurchaseOrderMP_ApprovalController.class.getName()).log(Level.SEVERE, null, ex);
        }
        //user access: hide the buttons of the actions this user may not use (keys as in PurchaseOrderScreens)
        ScreenAccess.of(poApp, this)
                .action("UPDATE", btnUpdate)
                .action("APPROVE", btnApprove)
                .action("RETURN", btnReturn)
                .action("DISAPPROVE", btnDisapprove)
                .action("VOID", btnVoid)
                .action("PRINT", btnPrint)
                .apply();
    }

    private void loadRecordSearch() {
        ScreenFooter.showCompany(lblSource, poApp, psCompanyID);

    }

    private void initAll() {
        PurchaseOrderProfileView.apply(poProfile, lblBarcode, tfBarcode, lblDescription, tfDescription,
                lblBrand, tfBrand, lblModel, tfModel, lblCategory, tfCategory, lblMeasure, tfMeasure,
                lblVariant, tfVariant, chkbPreOwned);
        chkbPreOwned.setDisable(true); //shown only (integsys enabled it here but never saved it)
        initAdditionalInfo();
        initButtonsClickActions();
        initTextFieldFocus();
        initTextAreaFocus();
        initTextFieldKeyPressed();
        initDatePickerActions();
        initTextFieldPattern();
        initTableMain();
        initTableDetail();
        initTextFieldsProperty();
        initCheckBoxActions();
        tblVwPurchaseOrder.setOnMouseClicked(this::tblVwMain_Clicked);
        tblVwOrderDetails.setOnMouseClicked(this::tblVwDetail_Clicked);
        pnEditMode = EditMode.UNKNOWN;
        initButtons(pnEditMode);
        initFields(pnEditMode);
    }

    private void loadRecordMaster() {
        try {
            tfTransactionNo.setText(poPurchasingController.PurchaseOrderGeneral().Master().getTransactionNo());
            lblTransactionStatus.setText(poPurchasingController.PurchaseOrderGeneral().getStatusValue());
            dpTransactionDate.setValue(CustomCommonUtil.parseDateStringToLocalDate(SQLUtil.dateFormat(poPurchasingController.PurchaseOrderGeneral().Master().getTransactionDate(), SQLUtil.FORMAT_SHORT_DATE)));
            tfSupplier.setText(poPurchasingController.PurchaseOrderGeneral().Master().Supplier().getCompanyName() != null ? poPurchasingController.PurchaseOrderGeneral().Master().Supplier().getCompanyName() : "");
            tfDestination.setText(poPurchasingController.PurchaseOrderGeneral().Master().Branch().getBranchName() != null ? poPurchasingController.PurchaseOrderGeneral().Master().Branch().getBranchName() : "");
            tfReferenceNo.setText(poPurchasingController.PurchaseOrderGeneral().Master().getReference());
            tfTerm.setText(poPurchasingController.PurchaseOrderGeneral().Master().Term().getDescription() != null ? poPurchasingController.PurchaseOrderGeneral().Master().Term().getDescription() : "");
            taRemarks.setText(poPurchasingController.PurchaseOrderGeneral().Master().getRemarks());
            dpExpectedDlvrDate.setValue(CustomCommonUtil.parseDateStringToLocalDate(SQLUtil.dateFormat(poPurchasingController.PurchaseOrderGeneral().Master().getExpectedDate(), SQLUtil.FORMAT_SHORT_DATE)));
            tfDiscountRate.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getDiscount().doubleValue()));
            tfDiscountAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getAdditionalDiscount(), true));
            chkbAdvancePayment.setSelected(poPurchasingController.PurchaseOrderGeneral().Master().getWithAdvPaym() == true);
            chkbPreOwned.setSelected(poPurchasingController.PurchaseOrderGeneral().Master().getPreOwned());
            tfAdvancePRate.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getDownPaymentRatesPercentage().doubleValue()));
            tfAdvancePAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getDownPaymentRatesAmount(), true));
            tfTotalAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getTranTotal(), true));
            tfNetAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getNetTotal(), true));
        } catch (GuanzonException | SQLException ex) {
            Logger.getLogger(PurchaseOrderMP_ApprovalController.class.getName()).log(Level.SEVERE, null, ex);
        }

    }

    private void loadRecordDetail() {
        try {
            if (pnTblDetailRow < 0 || pnTblDetailRow > poPurchasingController.PurchaseOrderGeneral().getDetailCount() - 1) {
                return;
            }
            boolean lbShow = JFXUtil.isObjectEqualTo(pnEditMode, EditMode.UPDATE, EditMode.ADDNEW)
                    && JFXUtil.isObjectEqualTo(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).getSouceCode(), null, "");
            JFXUtil.setDisabled(!lbShow, tfCost);
            if (pnTblDetailRow >= 0) {
                tfBarcode.setText(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).Inventory().getBarCode() != null ? poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).Inventory().getBarCode() : "");
                tfDescription.setText(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).Inventory().getDescription() != null ? poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).Inventory().getDescription() : "");
                tfBrand.setText(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).Inventory().Brand().getDescription());
                tfModel.setText(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).Inventory().Model().getDescription());
                tfColor.setText(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).Inventory().Color().getDescription());
                tfCategory.setText(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).Inventory().Category().getDescription());
                tfInventoryType.setText(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).Inventory().InventoryType().getDescription());
                tfMeasure.setText(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).Inventory().Measure().getDescription());
                if (poProfile.isUnits()) {
                    tfVariant.setText(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).Inventory().Variant().getDescription());
                }
                tfClass.setText(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).InventoryMaster().getInventoryClassification());
                tfAMC.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).InventoryMaster().getAverageCost()));
                tfROQ.setText("0");
                double lnRO = 0, lnBO = 0, lnQOH = 0, lnRequestQuantity = 0;
                switch (poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).getSouceCode()) {
                    case PurchaseOrderStatus.SourceCode.STOCKREQUEST:
                        lnRO = poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).InvStockRequestDetail().getReceived();
                        lnBO = poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).InvStockRequestDetail().getBackOrder();
                        lnQOH = poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).InvStockRequestDetail().getQuantityOnHand();
                        lnRequestQuantity = poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).InvStockRequestDetail().getApproved();
                        break;
                    case PurchaseOrderStatus.SourceCode.POQUOTATION:
                        lnRO = 0;
                        lnBO = 0;
                        lnQOH = 0;
                        lnRequestQuantity = poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).POQuotationDetail().getQuantity();
                        break;
                }
                tfRO.setText(CustomCommonUtil.setDecimalValueToIntegerFormat(lnRO));
                tfBO.setText(CustomCommonUtil.setDecimalValueToIntegerFormat(lnBO));
                tfQOH.setText(CustomCommonUtil.setDecimalValueToIntegerFormat(lnQOH));
                tfCost.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).getUnitPrice().doubleValue(), true));
                tfRequestQuantity.setText(CustomCommonUtil.setDecimalValueToIntegerFormat(lnRequestQuantity));
                tfOrderQuantity.setText(poProfile.formatQuantity(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).getQuantity().doubleValue()));
                tfAddlInfo.setText(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).getAdditionalInfo());
            }
        } catch (GuanzonException | SQLException ex) {
            Logger.getLogger(PurchaseOrderMP_ApprovalController.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

    private void initButtonsClickActions() {
        List<Button> buttons = Arrays.asList(btnUpdate, btnSave, btnCancel, btnVoid, btnReturn,
                btnPrint, btnRetrieve, btnTransHistory, btnClose, btnApprove, btnDisapprove);

        buttons.forEach(button -> button.setOnAction(this::handleButtonAction));

    }

    private void handleButtonAction(ActionEvent event) {
        try {
            poJSON = new JSONObject();
            String lsButton = ((Button) event.getSource()).getId();
            switch (lsButton) {
                case "btnUpdate":
                    poJSON = poPurchasingController.PurchaseOrderGeneral().UpdateTransaction();
                    pnEditMode = poPurchasingController.PurchaseOrderGeneral().getEditMode();
                    if ("error".equals((String) poJSON.get("result"))) {
                        ShowMessageFX.Warning((String) poJSON.get("message"), "Warning", null);
                    }
                    clearDetailFields();
                    pnTblDetailRow = -1;
                    loadTableDetail();
                    pagination.toFront();
                    break;
                case "btnApprove":
                    //Commented below script requested by ma'am Sheryl, Replaced by message box above.
                    //-Arsiela 11-12-2025 01:22:01 PM
                    if (ShowMessageFX.YesNo(null, psFormName, "Are you sure you want to approve transaction?")) {
                        poJSON = ScreenSignals.changed(poPurchasingController.PurchaseOrderGeneral().ApproveTransaction(""));
                        if (!"success".equals((String) poJSON.get("result"))) {
                            ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                            break;
                        }

                        //the real result: approved, or still waiting for the approval matrix (PO user test MC-17)
                        ShowMessageFX.Information((String) poJSON.get("message"), psFormName, null);

                        if (!"success".equals((poJSON = poPurchasingController.PurchaseOrderGeneral().OpenTransaction(poPurchasingController.PurchaseOrderGeneral().Master().getTransactionNo())).get("result"))) {
                            ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                            return;
                        }

                        if (ShowMessageFX.YesNo(null, psFormName, "Do you want to print this transaction?")) {
                            poJSON = poPurchasingController.PurchaseOrderGeneral().printTransaction(poProfile.getPrintType());
                            if (!"success".equals((String) poJSON.get("result"))) {
                                ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                            }
                        }
                        clearMasterFields();
                        clearDetailFields();
                        detail_data.clear();
                        pnEditMode = EditMode.UNKNOWN;
                        pnTblDetailRow = -1;
                        //this code below use to highlight tblpurchase
                        tblVwPurchaseOrder.refresh();
                        if (PurchaseOrderStatus.APPROVED.equals(poPurchasingController.PurchaseOrderGeneral().Master().getTransactionStatus())) {
                            main_data.get(pnTblMainRow).setIndex05(PurchaseOrderStatus.APPROVED);
                        }
                        pagination.toBack();
                    } else {
                        return;
                    }
                    break;
                case "btnSave":
                    if (!ShowMessageFX.YesNo(null, psFormName, "Are you sure you want to save?")) {
                        return;
                    }
                    LocalDate selectedLocalDate = dpTransactionDate.getValue();
                    if (!psOldDate.isEmpty()) {
                        if (!CustomCommonUtil.formatLocalDateToShortString(selectedLocalDate).equals(psOldDate) && tfReferenceNo.getText().isEmpty()) {
                            ShowMessageFX.Warning("A reference number is required for backdated transactions.", psFormName, null);
                            return;
                        }
                    }

                    pnTblDetailRow = -1;
                    if (pnEditMode == EditMode.UPDATE) {
                        poPurchasingController.PurchaseOrderGeneral().Master().setModifiedDate(poApp.getServerDate());
                        poPurchasingController.PurchaseOrderGeneral().Master().setModifyingId(poApp.getUserID());
                        for (int i = 0; i < poPurchasingController.PurchaseOrderGeneral().getDetailCount(); i++) {
                            poPurchasingController.PurchaseOrderGeneral().Detail(i).setModifiedDate(poApp.getServerDate());
                        }
                    }

                    poJSON = poPurchasingController.PurchaseOrderGeneral().isDetailHasZeroQty();
                    if (!"success".equals((String) poJSON.get("result"))) {
                        if ("true".equals((String) poJSON.get("warning"))) {
                            ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                            pnTblDetailRow = (int) poJSON.get("tableRow");
                            loadTableDetail();
                            loadRecordDetail();
                            initDetailFocus();
                            return;
                        } else {
                            if (!ShowMessageFX.YesNo((String) poJSON.get("message"), psFormName, null)) {
                                pnTblDetailRow = (int) poJSON.get("tableRow");
                                loadTableDetail();
                                loadRecordDetail();
                                initDetailFocus();
                                return;
                            }
                        }
                    }
                    poJSON = ScreenSignals.changed(poPurchasingController.PurchaseOrderGeneral().SaveTransaction());
                    if (!"success".equals((String) poJSON.get("result"))) {
                        ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                        loadTableDetail();
                        return;
                    }
                    ShowMessageFX.Information((String) poJSON.get("message"), psFormName, null);
                    poJSON = poPurchasingController.PurchaseOrderGeneral().OpenTransaction(poPurchasingController.PurchaseOrderGeneral().Master().getTransactionNo());
                    if ("error".equals(poJSON.get("result"))) {
                        ShowMessageFX.Information((String) poJSON.get("message"), psFormName, null);
                        return;
                    } else {
                        if (poPurchasingController.PurchaseOrderGeneral().Master().getConvertedTransactionStatus().equals(PurchaseOrderStatus.CONFIRMED)) {
                            if (ShowMessageFX.YesNo(null, psFormName, "Do you want to approve this transaction?")) {
                                if ("success".equals((poJSON = ScreenSignals.changed(poPurchasingController.PurchaseOrderGeneral().ApproveTransaction(""))).get("result"))) {
                                    ShowMessageFX.Information((String) poJSON.get("message"), psFormName, null);
                                } else {
                                    ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                                    return;
                                }
                            }
                        }
                    }

                    // Print Transaction Prompt
                    if (ShowMessageFX.YesNo(null, psFormName, "Do you want to print this transaction?")) {
                        poJSON = poPurchasingController.PurchaseOrderGeneral().printTransaction(poProfile.getPrintType());
                        if (!"success".equals((String) poJSON.get("result"))) {
                            ShowMessageFX.Warning((String) poJSON.get("message"), "Print Purchase Order", null);
                        }
                    }
                    poJSON = poPurchasingController.PurchaseOrderGeneral().OpenTransaction(poPurchasingController.PurchaseOrderGeneral().Master().getTransactionNo());
                    loadRecordMaster();
                    loadRecordDetail();
                    loadTableDetail();
                    pnEditMode = poPurchasingController.PurchaseOrderGeneral().getEditMode();
                    pagination.toBack();
                    break;
                case "btnCancel":
                    if (ShowMessageFX.YesNo(null, "Cancel Confirmation", "Are you sure you want to cancel?")) {
                        clearMasterFields();
                        clearDetailFields();
                        detail_data.clear();
                        poJSON = poPurchasingController.PurchaseOrderGeneral().OpenTransaction(poPurchasingController.PurchaseOrderGeneral().Master().getTransactionNo());
                        if ("success".equals((String) poJSON.get("result"))) {
                            pnTblDetailRow = -1;
                            loadRecordMaster();
                            clearDetailFields();
                            pnEditMode = poPurchasingController.PurchaseOrderGeneral().getEditMode();
                            loadTableDetail();
                            pagination.toBack();
                        }
                    }
                    break;
                case "btnPrint":
                    poJSON = poPurchasingController.PurchaseOrderGeneral().printTransaction(poProfile.getPrintType());
                    if ("error".equals((String) poJSON.get("result"))) {
                        ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                    }
                    break;
                case "btnRetrieve":
                    loadTableMain();
                    break;
                case "btnTransHistory":
                    if (pnEditMode != EditMode.READY && pnEditMode != EditMode.UPDATE) {
                        ShowMessageFX.Warning("No transaction status history to load!", psFormName, null);
                        return;
                    }

                    try {
                        poPurchasingController.PurchaseOrderGeneral().ShowStatusHistory();
                    } catch (NullPointerException npe) {
                        Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(npe), npe);
                        ShowMessageFX.Error("No transaction status history to load!", psFormName, null);
                    } catch (Exception ex) {
                        Logger.getLogger(getClass().getName()).log(Level.SEVERE, MiscUtil.getException(ex), ex);
                        ShowMessageFX.Error(MiscUtil.getException(ex), psFormName, null);
                    }
                    break;
                case "btnReturn":
                    if (ShowMessageFX.YesNo(null, psFormName, "Are you sure you want to return transaction?")) {
                        //a return needs its reason (PO-ISS-02; PO user test MC-19)
                        String lsReturnReason = ShowMessageFX.InputText("Reason for the return:", psFormName, null);
                        if (lsReturnReason == null || lsReturnReason.trim().isEmpty()) {
                            return;
                        }
                        poJSON = ScreenSignals.changed(poPurchasingController.PurchaseOrderGeneral().ReturnTransaction(lsReturnReason.trim()));
                        if (!"success".equals((String) poJSON.get("result"))) {
                            ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                            break;
                        }
                        ShowMessageFX.Information((String) poJSON.get("message"), psFormName, null);
                        clearMasterFields();
                        clearDetailFields();
                        detail_data.clear();
                        pnEditMode = EditMode.UNKNOWN;

                        tblVwPurchaseOrder.refresh();
                        main_data.get(pnTblMainRow).setIndex05(PurchaseOrderStatus.RETURNED);
                    } else {
                        return;
                    }
                    break;
                case "btnDisapprove": {
                    //reject a PO waiting for approval, APPROVED+ included (PO user test MC-20)
                    String lsReason = ShowMessageFX.InputText("Reason for the disapproval:", psFormName, null);
                    if (lsReason == null || lsReason.trim().isEmpty()) {
                        return;
                    }
                    poJSON = ScreenSignals.changed(poPurchasingController.PurchaseOrderGeneral().DisapproveTransaction(lsReason));
                    if (!"success".equals((String) poJSON.get("result"))) {
                        ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                        break;
                    }
                    ShowMessageFX.Information((String) poJSON.get("message"), psFormName, null);
                    clearMasterFields();
                    clearDetailFields();
                    detail_data.clear();
                    pnEditMode = EditMode.UNKNOWN;
                    tblVwPurchaseOrder.refresh();
                    main_data.get(pnTblMainRow).setIndex05(PurchaseOrderStatus.CANCELLED);
                    break;
                }
                case "btnVoid":

                    if (ShowMessageFX.YesNo(null, psFormName, "Are you sure you want to void transaction?")) {
                        poJSON = ScreenSignals.changed(poPurchasingController.PurchaseOrderGeneral().VoidTransaction(""));
                        if (!"success".equals((String) poJSON.get("result"))) {
                            ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                            break;
                        }
                        ShowMessageFX.Information((String) poJSON.get("message"), psFormName, null);
                        clearMasterFields();
                        clearDetailFields();
                        detail_data.clear();
                        pnEditMode = EditMode.UNKNOWN;

                        //this code below use to highlight tblpurchase
                        tblVwPurchaseOrder.refresh();
                        main_data.get(pnTblMainRow).setIndex05(PurchaseOrderStatus.VOID);
                    } else {
                        return;
                    }
                    break;
                case "btnClose":
                    if (ShowMessageFX.YesNo("Are you sure you want to close this form?", psFormName, null)) {
                        closeScreen(AnchorMain);
                    }
                    break;
                default:
                    ShowMessageFX.Warning("Please contact admin to assist about no button available", psFormName, null);
                    break;
            }
            initButtons(pnEditMode);
            initFields(pnEditMode);
        } catch (CloneNotSupportedException | SQLException | GuanzonException | ParseException ex) {
            Logger.getLogger(PurchaseOrderMP_ApprovalController.class.getName()).log(Level.SEVERE, null, ex);
        }
    }

    private void initTextFieldFocus() {
        List<TextField> loTxtField = Arrays.asList(tfReferenceNo, tfDiscountRate, tfDiscountAmount,
                tfAdvancePRate, tfAdvancePAmount, tfOrderQuantity, tfSearchReferenceNo);
        loTxtField.forEach(tf -> tf.focusedProperty().addListener(txtField_Focus));
    }

    private void initTextAreaFocus() {
        taRemarks.focusedProperty().addListener(txtArea_Focus);
    }
    final ChangeListener<? super Boolean> txtField_Focus = (o, ov, nv) -> {
        TextField loTextField = (TextField) ((ReadOnlyBooleanPropertyBase) o).getBean();
        String lsTextFieldID = loTextField.getId();
        String lsValue = loTextField.getText();
        if (lsValue == null) {
            return;
        }
        poJSON = new JSONObject();
        if (!nv) {
            /*Lost Focus*/
            switch (lsTextFieldID) {
                case "tfReferenceNo":
                    poPurchasingController.PurchaseOrderGeneral().Master().setReference(lsValue);
                    break;
                case "tfDiscountRate":
                    lsValue = JFXUtil.removeComma(lsValue);
                    poJSON = poPurchasingController.PurchaseOrderGeneral().setDiscountRate(lsValue);
                    if (!"success".equals((String) poJSON.get("result"))) {
                        ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                    }
                    tfDiscountRate.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getDiscount().doubleValue()));
                    tfNetAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getNetTotal(), true));
                    break;
                case "tfDiscountAmount":
                    lsValue = JFXUtil.removeComma(lsValue);
                    poJSON = poPurchasingController.PurchaseOrderGeneral().setDiscountAmount(lsValue);
                    if (!"success".equals((String) poJSON.get("result"))) {
                        ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                    }
                    tfDiscountAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getAdditionalDiscount(), true));
                    tfNetAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getNetTotal(), true));
                    break;
                case "tfAdvancePRate":
                    lsValue = JFXUtil.removeComma(lsValue);
                    poJSON = poPurchasingController.PurchaseOrderGeneral().setAdvancePaymentRate(lsValue);
                    if (!"success".equals((String) poJSON.get("result"))) {
                        ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                    }

                    tfAdvancePRate.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getDownPaymentRatesPercentage().doubleValue()));
                    tfNetAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getNetTotal(), true));
                    break;
                case "tfAdvancePAmount":
                    lsValue = JFXUtil.removeComma(lsValue);
                    poJSON = poPurchasingController.PurchaseOrderGeneral().setAdvancePaymentAmount(lsValue);
                    if (!"success".equals((String) poJSON.get("result"))) {
                        ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                    }
                    tfAdvancePAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getDownPaymentRatesAmount(), true));
                    tfNetAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getNetTotal(), true));
                    break;
                case "tfOrderQuantity":
                    break;
                case "tfSearchReferenceNo":
                    psReferID = tfSearchReferenceNo.getText();
                    loadTableMain();
                    break;
                case "tfCost":
                    lsValue = JFXUtil.removeComma(lsValue);
                    setOrderCost(lsValue);
                    loadTableDetailAndSelectedRow();
                    break;
            }
        } else {
            loTextField.selectAll();
        }
    };
    final ChangeListener<? super Boolean> txtArea_Focus = (o, ov, nv) -> {
        TextArea loTextArea = (TextArea) ((ReadOnlyBooleanPropertyBase) o).getBean();
        String lsTextAreaID = loTextArea.getId();
        String lsValue = loTextArea.getText();
        if (lsValue == null) {
            return;
        }
        if (!nv) {
            /*Lost Focus*/
            switch (lsTextAreaID) {
                case "taRemarks":
                    poPurchasingController.PurchaseOrderGeneral().Master().setRemarks(lsValue);
                    break;
            }
        } else {
            loTextArea.selectAll();
        }
    };

    private void initTextFieldKeyPressed() {
        List<TextField> loTxtField = Arrays.asList(tfAdvancePAmount,
                tfReferenceNo, tfDiscountRate, tfDiscountAmount,
                tfAdvancePRate,
                tfOrderQuantity, tfSearchSupplier, tfSearchReferenceNo, tfCost);

        loTxtField.forEach(tf -> tf.setOnKeyPressed(event -> txtField_KeyPressed(event)));
    }

    private void txtField_KeyPressed(KeyEvent event) {
        TextField lsTxtField = (TextField) event.getSource();
        String txtFieldID = ((TextField) event.getSource()).getId();
        String lsValue = "";
        if (lsTxtField.getText() == null) {
            lsValue = "";
        } else {
            lsValue = lsTxtField.getText();
        }
        poJSON = new JSONObject();
        try {
            if (null != event.getCode()) {
                switch (event.getCode()) {
                    case TAB:
                    case ENTER:
                    case F3:
                        switch (txtFieldID) {
                            case "tfDestination":
                                poJSON = poPurchasingController.PurchaseOrderGeneral().SearchDestination(lsValue, false);
                                if ("error".equals(poJSON.get("result"))) {
                                    ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                                    tfDestination.setText("");
                                    break;
                                }
                                tfDestination.setText(poPurchasingController.PurchaseOrderGeneral().Master().Branch().getBranchName());
                                break;
                            case "tfSearchSupplier":
                                poJSON = poPurchasingController.PurchaseOrderGeneral().SearchSupplier(lsValue, false);
                                if ("error".equals(poJSON.get("result"))) {
                                    ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                                    tfSupplier.setText("");
                                    break;
                                }
                                psSupplierID = poPurchasingController.PurchaseOrderGeneral().Master().getSupplierID();
                                tfSearchSupplier.setText(poPurchasingController.PurchaseOrderGeneral().Master().Supplier().getCompanyName());
                                loadTableMain();
                                break;
                            case "tfTerm":
                                poJSON = poPurchasingController.PurchaseOrderGeneral().SearchTerm(lsValue, false);
                                if ("error".equals(poJSON.get("result"))) {
                                    ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                                    tfTerm.setText("");
                                    break;
                                }
                                tfTerm.setText(poPurchasingController.PurchaseOrderGeneral().Master().Term().getDescription());
                                break;

                        }
                        event.consume();
                        switch (txtFieldID) {
                            case "tfDestination":
                            case "tfTerm":
                            case "tfAdvancePAmount":
                            case "tfAdvancePRate":
                            case "tfDiscountRate":
                            case "tfDiscountAmount":
                            case "tfSearchReferenceNo":
                                CommonUtils.SetNextFocus((TextField) event.getSource());
                                break;
                            case "tfCost":
                                setOrderCost(tfCost.getText().replace(",", ""));
                                loadTableDetailAndSelectedRow();
                                break;
                            case "tfOrderQuantity":
                                setOrderQuantityToDetail(tfOrderQuantity.getText());
                                poJSON = poPurchasingController.PurchaseOrderGeneral().netTotalChecker(pnTblDetailRow);
                                if ("error".equals(poJSON.get("result"))) {
                                    ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                                    tfOrderQuantity.setText("0");
                                    loadRecordMaster();
                                    loadTableDetailAndSelectedRow();
                                    break;
                                }
                                if (!detail_data.isEmpty() && pnTblDetailRow < detail_data.size() - 1) {
                                    pnTblDetailRow++;
                                }
                                CommonUtils.SetNextFocus((TextField) event.getSource());
                                loadTableDetailAndSelectedRow();
                                break;
                        }
                        event.consume();
                        break;
                    case UP:
                        setOrderQuantityToDetail(tfOrderQuantity.getText());
                        poJSON = poPurchasingController.PurchaseOrderGeneral().netTotalChecker(pnTblDetailRow);
                        if ("error".equals(poJSON.get("result"))) {
                            ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                            tfOrderQuantity.setText("0");
                            loadRecordMaster();
                            loadTableDetailAndSelectedRow();
                            break;
                        }
                        if (!lsTxtField.equals("tfBrand") && !lsTxtField.equals("tfModel")) {
                            if (pnTblDetailRow > 0 && !detail_data.isEmpty()) {
                                pnTblDetailRow--;
                            }
                        }

                        // Prevent going from 'tfOrderQuantity' to 'taRemarks'
                        if (!lsTxtField.equals("tfBrand") && !lsTxtField.equals("tfOrderQuantity")) {
                            CommonUtils.SetPreviousFocus((TextField) event.getSource());
                        }
                        loadTableDetailAndSelectedRow();
                        event.consume();
                        break;
                    case DOWN:
                        setOrderQuantityToDetail(tfOrderQuantity.getText());
                        poJSON = poPurchasingController.PurchaseOrderGeneral().netTotalChecker(pnTblDetailRow);
                        if ("error".equals(poJSON.get("result"))) {
                            ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                            tfOrderQuantity.setText("0");
                            loadRecordMaster();
                            loadTableDetailAndSelectedRow();
                            break;
                        }
                        if ("tfOrderQuantity".equals(lsTxtField.getId())) {
                            if (!detail_data.isEmpty() && pnTblDetailRow < detail_data.size() - 1) {
                                pnTblDetailRow++;
                            }
                        }
                        CommonUtils.SetNextFocus(lsTxtField);
                        loadTableDetailAndSelectedRow();
                        event.consume(); // Consume event after handling focus
                        break;
                    default:
                        break;

                }
            }
        } catch (ExceptionInInitializerError | SQLException | GuanzonException | NullPointerException ex) {
            Logger.getLogger(PurchaseOrderMP_ApprovalController.class
                    .getName()).log(Level.SEVERE, null, ex);
        }
    }

    private void setOrderCost(String fsValue) {
        if (fsValue.isEmpty()) {
            fsValue = "0.0000";
        }

        double lnCostDetail = Double.parseDouble(fsValue);
        if (lnCostDetail < 0.0000) {
            ShowMessageFX.Warning("Invalid Order Cost", psFormName, null);
            fsValue = "0.0000";
        }

        poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).setUnitPrice(lnCostDetail);
        tfCost.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).getUnitPrice(), true));
    }

    private void setOrderQuantityToDetail(String fsValue) {
        double lnQuantity = poProfile.parseQuantity(fsValue);
        if (lnQuantity < 0) {
            ShowMessageFX.Warning("Invalid Order Quantity", psFormName, null);
            lnQuantity = 0;
        }
        if (pnTblDetailRow < 0) {
            lnQuantity = 0;
            ShowMessageFX.Warning("Invalid row to update.", psFormName, null);
            clearDetailFields();
            int detailCount = poPurchasingController.PurchaseOrderGeneral().getDetailCount();
            pnTblDetailRow = detailCount > 0 ? detailCount - 1 : 0;
        }
        double lnRequestQuantity = 0;
        try {
            if (PurchaseOrderStatus.SourceCode.POQUOTATION.equals(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).getSouceCode())) {
                lnRequestQuantity = poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).POQuotationDetail().getQuantity();
            } else {
                lnRequestQuantity = poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).InvStockRequestDetail().getApproved();
            }
            if (!poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).getSouceNo().isEmpty()) {
                if (lnQuantity > lnRequestQuantity) {
                    ShowMessageFX.Warning("Invalid order quantity entered. The item is from a stock request, and the order quantity must not be greater than the requested quantity.", psFormName, null);
                    lnQuantity = 0;

                }
            }
        } catch (GuanzonException | SQLException ex) {
            Logger.getLogger(PurchaseOrderMP_ApprovalController.class.getName()).log(Level.SEVERE, null, ex);
        }
        poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).setQuantity(lnQuantity);
        tfOrderQuantity.setText(poProfile.formatQuantity(poPurchasingController.PurchaseOrderGeneral().Detail(pnTblDetailRow).getQuantity().doubleValue()));
    }

    private void initTextFieldPattern() {
        JFXUtil.inputDecimalOnly(tfDiscountRate, tfAdvancePRate);
        JFXUtil.setCommaFormatter(tfCost, tfDiscountAmount, tfAdvancePAmount);
        if (poProfile.isDecimalQuantity()) {
            JFXUtil.setCommaFormatter(tfOrderQuantity); //LP, Monarch Food
        } else {
            CustomCommonUtil.inputIntegersOnly(tfOrderQuantity);
        }
    }

    private void initDatePickerActions() {
        dpTransactionDate.setOnAction(e -> {
            if (pnEditMode == EditMode.UPDATE) {
                LocalDate selectedLocalDate = dpTransactionDate.getValue();
                LocalDate transactionDate = new java.sql.Date(poPurchasingController.PurchaseOrderGeneral().Master().getTransactionDate().getTime()).toLocalDate();
                if (selectedLocalDate == null) {
                    return;
                }
                LocalDate dateNow = LocalDate.now();
                String lsReferNo = tfReferenceNo.getText().trim();
                boolean approved = true;
                psOldDate = CustomCommonUtil.formatLocalDateToShortString(transactionDate);
                if (selectedLocalDate.isAfter(dateNow)) {
                    ShowMessageFX.Warning("Invalid to future date.", psFormName, null);
                    approved = false;
                }

                if (selectedLocalDate.isBefore(transactionDate) && lsReferNo.isEmpty()) {
                    ShowMessageFX.Warning("Invalid to backdate. Please enter a reference number first.", psFormName, null);
                    approved = false;
                }
                if (selectedLocalDate.isBefore(transactionDate) && !lsReferNo.isEmpty()) {
                    boolean proceed = ShowMessageFX.YesNo(
                            "You are changing the transaction date\n"
                            + "If YES, seek approval to proceed with the changed date.\n"
                            + "If NO, the transaction date will be remain.",
                            psFormName, null
                    );
                    if (proceed) {
                        if (poApp.getUserLevel() <= UserRight.ENCODER) {
                            poJSON = ShowDialogFX.getUserApproval(poApp);
                            if (!"success".equals((String) poJSON.get("result"))) {
                                approved = false;
                                return;
                            } else {
                                if (Integer.parseInt(poJSON.get("nUserLevl").toString()) <= UserRight.ENCODER) {
                                    ShowMessageFX.Warning("User is not an authorized approving officer..", psFormName, null);
                                    approved = false;
                                    return;
                                }
                                poPurchasingController.PurchaseOrderGeneral().setApproving((String) poJSON.get("sUserIDxx"));
                            }
                        }
                    } else {
                        approved = false;
                    }
                }
                if (approved) {
                    poPurchasingController.PurchaseOrderGeneral().Master().setTransactionDate(
                            SQLUtil.toDate(selectedLocalDate.toString(), SQLUtil.FORMAT_SHORT_DATE));
                } else {
                    poPurchasingController.PurchaseOrderGeneral().Master().setTransactionDate(
                            SQLUtil.toDate(psOldDate, SQLUtil.FORMAT_SHORT_DATE));
                }
                dpTransactionDate.setValue(CustomCommonUtil.parseDateStringToLocalDate(
                        SQLUtil.dateFormat(poPurchasingController.PurchaseOrderGeneral().Master().getTransactionDate(), SQLUtil.FORMAT_SHORT_DATE)));
            }
        }
        );

        dpExpectedDlvrDate.setOnAction(e
                -> {
            if (pnEditMode == EditMode.ADDNEW || pnEditMode == EditMode.UPDATE) {
                if (dpExpectedDlvrDate.getValue() != null) {
                    LocalDate selectedLocalDate = dpExpectedDlvrDate.getValue();
                    Date selectedDate = SQLUtil.toDate(selectedLocalDate.toString(), SQLUtil.FORMAT_SHORT_DATE);
                    Date transactionDate = poPurchasingController.PurchaseOrderGeneral().Master().getTransactionDate();
                    LocalDate transactionLocalDate = LocalDate.now();

                    if (selectedDate.before(transactionDate)) {
                        ShowMessageFX.Warning("Please select an expected delivery date that is on or after the transaction date.", "Invalid Expected Delivery Date", null);
                        dpExpectedDlvrDate.setValue(transactionLocalDate);
                        poPurchasingController.PurchaseOrderGeneral().Master().setExpectedDate(transactionDate);
                        return;
                    }

                    poPurchasingController.PurchaseOrderGeneral().Master().setExpectedDate(selectedDate);
                }
            }
        }
        );
    }

    private void initCheckBoxActions() {
        chkbAdvancePayment.setOnAction(event -> {
            if (pnEditMode == EditMode.ADDNEW || pnEditMode == EditMode.UPDATE) {
                poJSON = new JSONObject();
                if (tfTotalAmount.getText().isEmpty()
                        || Double.parseDouble(tfTotalAmount.getText().replace(",", "")) > 0.0000) {

                    if (chkbAdvancePayment.isSelected()) {
                        chkbAdvancePayment.setSelected(true);
                        poPurchasingController.PurchaseOrderGeneral().Master().setWithAdvPaym(true);
                    } else {
                        if (Double.parseDouble(tfAdvancePAmount.getText().replace(",", "")) > 0.0000
                                || Double.parseDouble(tfAdvancePRate.getText().replace(",", "")) > 0.00) {
                            if (ShowMessageFX.YesNo("An advance payment amount has already been entered. Are you sure you want to unselect it?", psFormName, null)) {
                                poPurchasingController.PurchaseOrderGeneral().Master().setWithAdvPaym(false);
                                chkbAdvancePayment.setSelected(false);
                                poPurchasingController.PurchaseOrderGeneral().Master().setDownPaymentRatesAmount(0.0000);
                                poPurchasingController.PurchaseOrderGeneral().Master().setDownPaymentRatesPercentage(0.00);
                                tfAdvancePRate.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getDownPaymentRatesPercentage().doubleValue()));
                                tfAdvancePAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getDownPaymentRatesAmount(), true));
                                poPurchasingController.PurchaseOrderGeneral().computeNetTotal();
                                tfNetAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getNetTotal(), true));
                            } else {
                                chkbAdvancePayment.setSelected(true);
                                poPurchasingController.PurchaseOrderGeneral().Master().setWithAdvPaym(true);
                                return;
                            }
                        } else {
                            poPurchasingController.PurchaseOrderGeneral().Master().setWithAdvPaym(false);
                            chkbAdvancePayment.setSelected(false);
                        }
                    }
                } else {
                    ShowMessageFX.Warning("Advance payment cannot be entered until the total amount is greater than 0.00.", psFormName, null);
                    poPurchasingController.PurchaseOrderGeneral().Master().setWithAdvPaym(false);
                    chkbAdvancePayment.setSelected(false);
                }
                initFields(pnEditMode);
            }
        });
    }

    private void clearMasterFields() {
        /* Master Fields*/
        lblTransactionStatus.setText("UNKNOWN");
        pnTblDetailRow = -1;
        dpTransactionDate.setValue(null);
        dpExpectedDlvrDate.setValue(null);
        taRemarks.setText("");
        psOldDate = "";
        CustomCommonUtil.setSelected(false, chkbAdvancePayment);
        CustomCommonUtil.setText("", tfTransactionNo,
                tfDestination, tfReferenceNo, tfTerm);
        CustomCommonUtil.setText("0.0000", tfTotalAmount, tfAdvancePAmount, tfAdvancePRate,
                tfDiscountAmount, tfDiscountRate, tfNetAmount);
    }

    private void clearDetailFields() {
        CustomCommonUtil.setText("", tfBarcode, tfDescription, tfBrand, tfModel,
                tfColor, tfCategory, tfInventoryType, tfMeasure, tfClass, tfAMC, tfVariant);
        CustomCommonUtil.setText("0", tfOrderQuantity, tfQOH, tfRequestQuantity, tfBO, tfRO, tfROQ);
        tfCost.setText("0.0000");
        tfAddlInfo.setText("");
    }

    private void initButtons(int fnEditMode) {
        boolean lbShow = (pnEditMode == EditMode.UPDATE);

        btnClose.setVisible(!lbShow);
        btnClose.setManaged(!lbShow);

        CustomCommonUtil.setVisible(lbShow, btnSave, btnCancel);
        CustomCommonUtil.setManaged(lbShow, btnSave, btnCancel);

        CustomCommonUtil.setVisible(false, btnApprove, btnDisapprove, btnReturn, btnVoid, btnUpdate, btnPrint);
        CustomCommonUtil.setManaged(false, btnApprove, btnDisapprove, btnReturn, btnVoid, btnUpdate, btnPrint);

        btnTransHistory.setVisible(fnEditMode != EditMode.UNKNOWN);
        btnTransHistory.setManaged(fnEditMode != EditMode.UNKNOWN);
        if (poPurchasingController.PurchaseOrderGeneral().Master().getPrint().equals("1")) {
            btnPrint.setText("Reprint");
        } else {
            btnPrint.setText("Print");
        }
        if (fnEditMode == EditMode.READY) {
            switch (poPurchasingController.PurchaseOrderGeneral().Master().getConvertedTransactionStatus()) {
                case PurchaseOrderStatus.CONFIRMED:
                    CustomCommonUtil.setVisible(true, btnApprove, btnDisapprove, btnReturn, btnVoid, btnUpdate, btnPrint);
                    CustomCommonUtil.setManaged(true, btnApprove, btnDisapprove, btnReturn, btnVoid, btnUpdate, btnPrint);
                    break;
                case PurchaseOrderStatus.APPROVED:
                    CustomCommonUtil.setVisible(true, btnPrint);
                    CustomCommonUtil.setManaged(true, btnPrint);
                    //Recheck the exact status
                    if(!poPurchasingController.PurchaseOrderGeneral().Master().getTransactionStatus().equals(poPurchasingController.PurchaseOrderGeneral().Master().getConvertedTransactionStatus())){
                        //APPROVED+ waits for the approval matrix: it can be approved again once authorized (PO user test MC-17)
                        CustomCommonUtil.setVisible(true, btnApprove, btnReturn, btnDisapprove);
                        CustomCommonUtil.setManaged(true, btnApprove, btnReturn, btnDisapprove);
                    }
                    break;
                case PurchaseOrderStatus.RETURNED:
                    CustomCommonUtil.setVisible(true, btnVoid,btnPrint);
                    CustomCommonUtil.setManaged(true, btnVoid,btnPrint);
                    break;
            }
        }
    }

    private void initFields(int fnEditMode) {
        boolean lbShow = (fnEditMode == EditMode.UPDATE);
        if (poPurchasingController.PurchaseOrderGeneral().Master().getConvertedTransactionStatus().equals(PurchaseOrderStatus.CONFIRMED)) {
            CustomCommonUtil.setDisable(!lbShow, AnchorMaster, AnchorDetails);
            CustomCommonUtil.setDisable(!lbShow,
                    dpTransactionDate, tfDestination, taRemarks,
                    dpExpectedDlvrDate, tfReferenceNo, tfTerm,
                    chkbAdvancePayment);

            CustomCommonUtil.setDisable(true, tfDescription, tfBarcode, tfDiscountRate, tfDiscountAmount,
                    tfAdvancePRate, tfAdvancePAmount, tfBarcode, tfDescription, tfCost, tfOrderQuantity);

            CustomCommonUtil.setDisable(!lbShow, tfOrderQuantity, tfCost);

            if (!tfReferenceNo.getText().isEmpty()) {
                dpTransactionDate.setDisable(!lbShow);
            }
            if (chkbAdvancePayment.isSelected()) {
                CustomCommonUtil.setDisable(!lbShow, tfAdvancePRate, tfAdvancePAmount);
            }
            if (poPurchasingController.PurchaseOrderGeneral().Master().getTranTotal().doubleValue() > 0.0000) {
                CustomCommonUtil.setDisable(!lbShow, tfDiscountRate, tfDiscountAmount);
            }
        } else {
            CustomCommonUtil.setDisable(true, AnchorMaster, AnchorDetails);
        }
        tfOrderQuantity.setDisable(!lbShow);
        if (tblVwPurchaseOrder.getItems().isEmpty()) {
            pagination.setVisible(false);
            pagination.setManaged(false);
        }
    }

    private void loadTableMain() {
        btnRetrieve.setDisable(true);
        ProgressIndicator progressIndicator = new ProgressIndicator();
        progressIndicator.setMaxHeight(50); // Set size to 200x200
        progressIndicator.setStyle("-fx-progress-color: #FF8201;");
        StackPane loadingPane = new StackPane(progressIndicator);
        loadingPane.setAlignment(Pos.CENTER); // Center it

        tblVwPurchaseOrder.setPlaceholder(loadingPane); // Show while loading
        progressIndicator.setVisible(true); // Make sure it's visible

        Task<Void> task = new Task<Void>() {
            @Override
            protected Void call() throws Exception {
                try {
                    main_data.clear();
                    poJSON = poPurchasingController.PurchaseOrderGeneral().getConfirmedPurchaseOrder(
                            psSupplierID,
                            psReferID);
                    if ("success".equals(poJSON.get("result"))) {
                        if (poPurchasingController.PurchaseOrderGeneral().getPOMasterCount() > 0) {
                            for (int lnCntr = 0; lnCntr <= poPurchasingController.PurchaseOrderGeneral().getPOMasterCount() - 1; lnCntr++) {
                                main_data.add(new ModelPurchaseOrder(
                                        String.valueOf(lnCntr + 1),
                                        poPurchasingController.PurchaseOrderGeneral().POMaster(lnCntr).Supplier().getCompanyName(),
                                        SQLUtil.dateFormat(poPurchasingController.PurchaseOrderGeneral().POMaster(lnCntr).getTransactionDate(), SQLUtil.FORMAT_SHORT_DATE),
                                        poPurchasingController.PurchaseOrderGeneral().POMaster(lnCntr).getTransactionNo(),
                                        "",
                                        "",
                                        "",
                                        "",
                                        "",
                                        ""));
                            }
                        } else {
                            main_data.clear();
                        }
                    }

                    Platform.runLater(() -> {
                        if (main_data.isEmpty()) {
                            tblVwPurchaseOrder.setPlaceholder(new Label("NO RECORD TO LOAD"));
                            tblVwPurchaseOrder.setItems(FXCollections.observableArrayList(main_data));
                        } else {
                            tblVwPurchaseOrder.setItems(FXCollections.observableArrayList(main_data));
                        }
                    });

                } catch (SQLException | GuanzonException ex) {
                    Logger.getLogger(PurchaseOrderMP_ApprovalController.class
                            .getName()).log(Level.SEVERE, null, ex);
                }
                return null;
            }

            @Override
            protected void succeeded() {
                progressIndicator.setVisible(false);
                btnRetrieve.setDisable(false);
                if (main_data == null || main_data.isEmpty()) {
                    tblVwPurchaseOrder.setPlaceholder(new Label("NO RECORD TO LOAD"));
                } else {
                    if (pagination != null) {
                        int pageCount = (int) Math.ceil((double) main_data.size() / pnTblMain_Page);
                        pagination.setPageCount(pageCount);
                        pagination.currentPageIndexProperty().addListener((obs, oldIndex, newIndex) -> createPage(newIndex.intValue()));
                    }
                    createPage(0);
                    pagination.setVisible(true);
                    pagination.setManaged(true);
                    tblVwPurchaseOrder.toFront();
                }
            }

            @Override
            protected void failed() {
                progressIndicator.setVisible(false);
                btnRetrieve.setDisable(false);
            }
        };
        Platform.runLater(task); //integsys ran it in a background thread, which raced with the screen on the same models
    }

    private Node createPage(int pageIndex) {
        int totalPages = (int) Math.ceil((double) main_data.size() / pnTblMain_Page);
        if (totalPages == 0) {
            totalPages = 1;
        }

        pageIndex = Math.max(0, Math.min(pageIndex, totalPages - 1));
        int fromIndex = pageIndex * pnTblMain_Page;
        int toIndex = Math.min(fromIndex + pnTblMain_Page, main_data.size());

        if (!main_data.isEmpty()) {
            tblVwPurchaseOrder.setItems(FXCollections.observableArrayList(main_data.subList(fromIndex, toIndex)));
        }

        if (pagination != null) { // Replace with your actual Pagination variable
            pagination.setPageCount(totalPages);
            pagination.setCurrentPageIndex(pageIndex);
        }

        return tblVwPurchaseOrder;
    }

    private void initTableMain() {
        JFXUtil.setColumnCenter(tblRowNo, tblDate, tblTransactionNo);
        JFXUtil.setColumnLeft(tblSupplier);
        JFXUtil.setColumnsIndexAndDisableReordering(tblVwPurchaseOrder);
        initTableHighlithers();
    }

    private void initTableHighlithers() {
        tblVwPurchaseOrder.setRowFactory(tv -> new TableRow<ModelPurchaseOrder>() {
            @Override
            protected void updateItem(ModelPurchaseOrder item, boolean empty) {
                super.updateItem(item, empty);

                if (item == null || empty) {
                    setStyle("");
                } else {
                    // Assuming empIndex05 corresponds to an employee status
                    String status = item.getIndex05(); // Replace with actual getter
                    switch (status) {
                        case PurchaseOrderStatus.APPROVED:
                            setStyle("-fx-background-color: #C1E1C1;");
                            break;
                        case PurchaseOrderStatus.VOID:
                            setStyle("-fx-background-color: #FAA0A0;");
                            break;
                        case PurchaseOrderStatus.RETURNED:
                            setStyle("-fx-background-color: #FAC898;");
                            break;
                        default:
                            setStyle("");
                            break;
                    }
                    tblVwPurchaseOrder.refresh();
                }
            }
        });
        tblVwOrderDetails.setRowFactory(tv -> new TableRow<ModelPurchaseOrderDetail>() {
            @Override
            protected void updateItem(ModelPurchaseOrderDetail item, boolean empty) {
                super.updateItem(item, empty);

                if (item == null || empty) {
                    setStyle("");
                } else {
                    String status = item.getIndex10(); // Replace with actual getter
                    switch (status) {
                        case "1":
                            setStyle("-fx-background-color: #FAA0A0;");
                            break;
                        default:
                            setStyle("");
                    }
                    tblVwOrderDetails.refresh();
                }
            }
        });
    }

    private void loadTableDetail() {
        ProgressIndicator progressIndicator = new ProgressIndicator();
        progressIndicator.setMaxSize(50, 50);
        progressIndicator.setStyle("-fx-accent: #FF8201;");

        StackPane loadingPane = new StackPane(progressIndicator);
        loadingPane.setAlignment(Pos.CENTER);
        loadingPane.setStyle("-fx-background-color: transparent;");

        detail_data.clear();
        tblVwOrderDetails.setPlaceholder(loadingPane);
        progressIndicator.setVisible(true);

        Task<List<ModelPurchaseOrderDetail>> task = new Task<List<ModelPurchaseOrderDetail>>() {
            @Override
            protected List<ModelPurchaseOrderDetail> call() throws Exception {
                try {
                    int detailCount = poPurchasingController.PurchaseOrderGeneral().getDetailCount();
                    if ((pnEditMode == EditMode.ADDNEW || pnEditMode == EditMode.UPDATE)) {
                        Model_PO_Detail lastDetail = poPurchasingController.PurchaseOrderGeneral().Detail(detailCount - 1);
                        if (lastDetail.getStockID() != null && !lastDetail.getStockID().isEmpty()) {
                            poPurchasingController.PurchaseOrderGeneral().AddDetail();
                            detailCount++;
                        }
                    }
                    double grandTotalAmount = 0.0000;
                    List<ModelPurchaseOrderDetail> detailsList = new ArrayList<>();

                    for (int lnCtr = 0; lnCtr < detailCount; lnCtr++) {
                        Model_PO_Detail orderDetail = poPurchasingController.PurchaseOrderGeneral().Detail(lnCtr);
                        double lnTotalAmount = orderDetail.getUnitPrice().doubleValue() * orderDetail.getQuantity().doubleValue();
                        grandTotalAmount += lnTotalAmount;
                        double lnRequestQuantity = 0;
                        String status = "0";
                        double lnTotalQty = 0.0000;
                        switch (poPurchasingController.PurchaseOrderGeneral().Detail(lnCtr).getSouceCode()) {
                            case PurchaseOrderStatus.SourceCode.STOCKREQUEST:
                                lnRequestQuantity = poPurchasingController.PurchaseOrderGeneral().Detail(lnCtr).InvStockRequestDetail().getApproved();
                                lnTotalQty = (poPurchasingController.PurchaseOrderGeneral().Detail(lnCtr).InvStockRequestDetail().getPurchase()
                                        + poPurchasingController.PurchaseOrderGeneral().Detail(lnCtr).InvStockRequestDetail().getIssued()
                                        + poPurchasingController.PurchaseOrderGeneral().Detail(lnCtr).InvStockRequestDetail().getCancelled());
                                if (!poPurchasingController.PurchaseOrderGeneral().Detail(lnCtr).getSouceNo().isEmpty()) {
                                    if (lnRequestQuantity != lnTotalQty) {
                                        status = "1";
                                    }
                                }
                                break;
                            case PurchaseOrderStatus.SourceCode.POQUOTATION:
                                lnRequestQuantity = poPurchasingController.PurchaseOrderGeneral().Detail(lnCtr).POQuotationDetail().getQuantity();
                                break;
                        }
                        detailsList.add(new ModelPurchaseOrderDetail(
                                String.valueOf(lnCtr + 1),
                                orderDetail.getSouceNo(),
                                orderDetail.Inventory().getBarCode(),
                                orderDetail.Inventory().getDescription(),
                                CustomCommonUtil.setIntegerValueToDecimalFormat(orderDetail.getUnitPrice(), true),
                                "0",
                                quantityText(lnRequestQuantity),
                                quantityText(orderDetail.getQuantity().doubleValue()),
                                CustomCommonUtil.setIntegerValueToDecimalFormat(lnTotalAmount, true),
                                status,
                                orderDetail.getAdditionalInfo()
                        ));
                    }
                    final double totalAmountFinal = grandTotalAmount;
                    Platform.runLater(() -> {
                        detail_data.setAll(detailsList); // Properly update list
                        tblVwOrderDetails.setItems(detail_data);
                        showAdditionalInfo();
                        if (pnEditMode == EditMode.ADDNEW || pnEditMode == EditMode.UPDATE) {
                            if (totalAmountFinal <= 0.0000) {
                                tfDiscountRate.setText("0.00");
                                tfAdvancePRate.setText("0.00");
                                tfDiscountAmount.setText("0.0000");
                                tfAdvancePAmount.setText("0.0000");
                                poPurchasingController.PurchaseOrderGeneral().Master().setAdditionalDiscount(0.0000);
                                poPurchasingController.PurchaseOrderGeneral().Master().setDiscount(0.00);
                                poPurchasingController.PurchaseOrderGeneral().Master().setDownPaymentRatesAmount(0.0000);
                                poPurchasingController.PurchaseOrderGeneral().Master().setDownPaymentRatesPercentage(0.00);
                            }
                            poPurchasingController.PurchaseOrderGeneral().Master().setTranTotal(totalAmountFinal);
                            poPurchasingController.PurchaseOrderGeneral().computeNetTotal();
                            tfDiscountRate.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getDiscount().doubleValue()));
                            tfAdvancePRate.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getDownPaymentRatesPercentage().doubleValue()));
                            tfTotalAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getTranTotal(), true
                            ));
                            tfNetAmount.setText(CustomCommonUtil.setIntegerValueToDecimalFormat(poPurchasingController.PurchaseOrderGeneral().Master().getNetTotal(), true));
                        }
                        reselectLastDetailRow();
                        initFields(pnEditMode);
                    });

                    return detailsList;

                } catch (GuanzonException | SQLException ex) {
                    Logger.getLogger(PurchaseOrderMP_ApprovalController.class.getName()).log(Level.SEVERE, null, ex);
                    return null;
                }
            }

            @Override
            protected void succeeded() {
                progressIndicator.setVisible(false);
            }

            @Override
            protected void failed() {
                progressIndicator.setVisible(false);
            }
        };

        Platform.runLater(task); //integsys ran it in a background thread, which raced with the screen on the same models
    }

    /**
     * Bundle / promo information (PO-BR-030): its own table column (the
     * columns are bound by position, so it reads the row's 11th value); shown
     * only on this screen. Hidden until the workstation has the column (see
     * showAdditionalInfo).
     */
    private void initAdditionalInfo() {
        tfAddlInfo.setEditable(false);
        setAdditionalInfoShown(false);
    }

    /** Shows the bundle / promo field and column only when PO_Detail has sAddlInfo here. */
    private void showAdditionalInfo() {
        setAdditionalInfoShown(poPurchasingController.PurchaseOrderGeneral().getDetailCount() > 0 && poPurchasingController.PurchaseOrderGeneral().Detail(0).hasAdditionalInfo());
    }

    private void setAdditionalInfoShown(boolean fbShown) {
        CustomCommonUtil.setVisible(fbShown, lblAddlInfo, tfAddlInfo);
        CustomCommonUtil.setManaged(fbShown, lblAddlInfo, tfAddlInfo);
        tblAddlInfoDetail.setVisible(fbShown);
    }

    private void initTableDetail() {
        JFXUtil.setColumnCenter(tblRowNoDetail, tblOrderNoDetail);
        JFXUtil.setColumnLeft(tblBarcodeDetail, tblDescriptionDetail);
        JFXUtil.setColumnRight(tblCostDetail, tblRequestQuantityDetail, tblOrderQuantityDetail, tblTotalAmountDetail, tblROQDetail);
        JFXUtil.setColumnsIndexAndDisableReordering(tblVwOrderDetails);
        //position 10 is the row's status, so the bundle / promo column reads its own value
        tblAddlInfoDetail.setCellValueFactory(new PropertyValueFactory<>("index11"));
        JFXUtil.setColumnLeft(tblAddlInfoDetail);
        initTableHighlithers();
    }

    private void reselectLastDetailRow() {
        if (pnTblDetailRow >= 0 && pnTblDetailRow < tblVwOrderDetails.getItems().size()) {
            tblVwOrderDetails.getSelectionModel().clearAndSelect(pnTblDetailRow);
            tblVwOrderDetails.getSelectionModel().focus(pnTblDetailRow);
        }
    }

    private void tblVwDetail_Clicked(MouseEvent event) {
        if (pnEditMode == EditMode.UPDATE || pnEditMode == EditMode.READY) {
            pnTblDetailRow = tblVwOrderDetails.getSelectionModel().getSelectedIndex();
            ModelPurchaseOrderDetail selectedItem = tblVwOrderDetails.getSelectionModel().getSelectedItem();
            if (event.getClickCount() == 1) {
                clearDetailFields();
                if (selectedItem != null) {
                    if (pnTblDetailRow >= 0) {
                        loadRecordDetail();
                        initDetailFocus();
                    }
                }
                initFields(pnEditMode);
            }
        }
    }

    private void tblVwMain_Clicked(MouseEvent event) {
        poJSON = new JSONObject();
        pnTblMainRow = tblVwPurchaseOrder.getSelectionModel().getSelectedIndex();
        if (pnTblMainRow < 0 || pnTblMainRow >= tblVwPurchaseOrder.getItems().size()) {
            ShowMessageFX.Warning("Please select valid purchase order information.", "Warning", null);
            return;
        }

        if (event.getClickCount() == 2) {
            ModelPurchaseOrder loSelectedPurchaseOrder = (ModelPurchaseOrder) tblVwPurchaseOrder.getSelectionModel().getSelectedItem();
            if (loSelectedPurchaseOrder != null) {
                String lsTransactionNo = loSelectedPurchaseOrder.getIndex04();
                try {
                    poJSON = poPurchasingController.PurchaseOrderGeneral().InitTransaction();
                    if ("success".equals((String) poJSON.get("result"))) {
                        poJSON = poPurchasingController.PurchaseOrderGeneral().OpenTransaction(lsTransactionNo);
                        if ("success".equals((String) poJSON.get("result"))) {
                            loadRecordMaster();
                            initTableDetail();
                            loadTableDetail();
                            pnTblDetailRow = -1;
                            clearDetailFields();
                            pnEditMode = poPurchasingController.PurchaseOrderGeneral().getEditMode();
                        } else {
                            ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                            pnEditMode = EditMode.UNKNOWN;
                        }
                        initButtons(pnEditMode);
                        initFields(pnEditMode);

                    }
                } catch (CloneNotSupportedException | SQLException | GuanzonException ex) {
                    Logger.getLogger(PurchaseOrderMP_ApprovalController.class
                            .getName()).log(Level.SEVERE, null, ex);
                    ShowMessageFX.Warning("Error loading data: " + ex.getMessage(), psFormName, null);
                }
            }
        }
    }

    private int moveToNextRow(TableView<?> table, TablePosition<?, ?> focusedCell) {
        if (table.getItems().isEmpty()) {
            return -1; // No movement possible
        }
        int nextRow = (focusedCell.getRow() + 1) % table.getItems().size();
        table.getSelectionModel().select(nextRow);
        return nextRow;
    }

    private int moveToPreviousRow(TableView<?> table, TablePosition<?, ?> focusedCell) {
        if (table.getItems().isEmpty()) {
            return -1; // No movement possible
        }
        int previousRow = (focusedCell.getRow() - 1 + table.getItems().size()) % table.getItems().size();
        table.getSelectionModel().select(previousRow);
        return previousRow;
    }

    private void tableKeyEvents(KeyEvent event) {
        TableView<?> currentTable = (TableView<?>) event.getSource();
        TablePosition<?, ?> focusedCell = currentTable.getFocusModel().getFocusedCell();

        if (focusedCell != null && "tblVwOrderDetails".equals(currentTable.getId())) {
            switch (event.getCode()) {
                case TAB:
                case DOWN:
                    pnTblDetailRow = pnTblDetailRow;
                    if (pnEditMode != EditMode.ADDNEW || pnEditMode != EditMode.UPDATE) {
                        pnTblDetailRow = moveToNextRow(currentTable, focusedCell);
                    }
                    break;
                case UP:
                    pnTblDetailRow = pnTblDetailRow;
                    if (pnEditMode != EditMode.ADDNEW || pnEditMode != EditMode.UPDATE) {
                        pnTblDetailRow = moveToPreviousRow(currentTable, focusedCell);
                    }
                    break;
                default:
                    return;
            }
            currentTable.getSelectionModel().select(pnTblDetailRow);
            currentTable.getFocusModel().focus(pnTblDetailRow);
            loadRecordDetail();
            initDetailFocus();
            event.consume();
        }
    }

    private void initTextFieldsProperty() {
        tfSearchSupplier.textProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                if (newValue.isEmpty()) {
                    poPurchasingController.PurchaseOrderGeneral().Master().setSupplierID("");
                    poPurchasingController.PurchaseOrderGeneral().Master().setAddressID("");
                    poPurchasingController.PurchaseOrderGeneral().Master().setContactID("");
                    tfSearchSupplier.setText("");
                    psSupplierID = "";
                    loadTableMain();
                }

            }
        });
        tfSearchReferenceNo.textProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) {
                if (newValue.isEmpty()) {
                    poPurchasingController.PurchaseOrderGeneral().Master().setReference("");
                    tfSearchReferenceNo.setText("");
                    psReferID = "";
                    loadTableMain();
                }
            }
        });
    }

    private void initDetailFocus() {
        if (pnEditMode == EditMode.UPDATE) {
            if (pnTblDetailRow >= 0) {
                tfOrderQuantity.requestFocus();
            }
        }
    }

    private void loadTableDetailAndSelectedRow() {
        if (pnTblDetailRow >= 0) {
            Platform.runLater(() -> {
                PauseTransition delay = new PauseTransition(Duration.millis(10));
                delay.setOnFinished(event -> {
                    Platform.runLater(() -> {
                        loadTableDetail();

                    });
                });
                delay.play();
            });
            loadRecordDetail();
            initDetailFocus();
        }
    }

    /** Quantity in the item table: with decimals for LP / Monarch Food, whole elsewhere. */
    private String quantityText(double fnValue) {
        return poProfile.isDecimalQuantity()
                ? CustomCommonUtil.setIntegerValueToDecimalFormat(fnValue)
                : CustomCommonUtil.setDecimalValueToIntegerFormat(fnValue);
    }
}
