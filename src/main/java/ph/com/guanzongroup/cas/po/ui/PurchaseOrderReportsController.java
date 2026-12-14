/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/javafx/FXMLController.java to edit this template
 */
package ph.com.guanzongroup.cas.po.ui;

import ph.com.guanzongroup.cas.po.ui.utility.ScreenShortcuts;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenFooter;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenAccess;
import java.net.URL;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanPropertyBase;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Pagination;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.LogWrapper;
import ph.com.guanzongroup.cas.po.services.PurchaseOrderControllers;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.cas.po.ui.model.ModelTableDetail;
import ph.com.guanzongroup.cas.po.ui.utility.CustomCommonUtil;
import ph.com.guanzongroup.cas.po.ui.utility.JFXUtil;

/**
 * FXML Controller class
 *
 * @author user
 */
public class PurchaseOrderReportsController implements Initializable, ScreenInterface {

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
    private String psFormName = "PO Summary Report";
    private LogWrapper logWrapper;
    private int pnEditMode;
    private JSONObject poJSON;
    private String psIndustryID = "";
    private String psCompanyID = "";
    private String psCategoryID = "";
    boolean isSummarized = true;
    
    private String searchBranch = "";
    private String searchDestination = "";
    private String searchSupplier = "";
    private String searchCategory = "";
    private LocalDate datefrom ;
    private Boolean isSearching = false;
    private volatile boolean isLoading = false;
    
    private static final int ROWS_PER_PAGE = 50;
    private List<ModelTableDetail> allData = new ArrayList<>();
    
    JSONArray data;

    private ObservableList<ModelTableDetail> detail_data = FXCollections.observableArrayList();
    ObservableList<String> Status = FXCollections.observableArrayList("ALL", "OPEN", "CONFIRMED", "PROCESSED", "CANCELLED", "VOID", "APPROVED", "POSTED", "RETURNED", "APPROVED+");

    @FXML
    private AnchorPane AnchorMain, apBrowse, apButton;

    @FXML
    private RadioButton rbPresentation01, rbPresentation02;

    @FXML
    private ToggleGroup presentation;

    @FXML
    private TextField tfCategory,
            tfBranch, tfDestination, tfSupplier;

    @FXML
    private DatePicker dpDateFrom, dpDateThru;

    @FXML
    private ComboBox cmbStatus;

    @FXML
    private HBox hbButtons;

    @FXML
    private Button btnPrint, btnRetrieve, btnClose;

    @FXML
    private TableView<ModelTableDetail> tblVwOrderDetails;

    @FXML
    private TableColumn<ModelTableDetail, String> index01, index02, index03, index04,
            index05, index06, index07, index08,
            index09, index10, index11, index12,
            index13, index14, index15, index16;

    @FXML
    private Pagination pagination;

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
        ScreenShortcuts.enterMovesOn(dpDateFrom, dpDateThru);
        poPurchasingController = new PurchaseOrderControllers(poApp, logWrapper);
        poJSON = poPurchasingController.PurchaseOrderGeneral().InitTransaction();
        poPurchasingController.PurchaseOrderGeneral().Master().setIndustryID(psIndustryID);
        poPurchasingController.PurchaseOrderGeneral().Master().setCompanyID(psCompanyID);
        if (!"success".equals(poJSON.get("result"))) {
            ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
        }
        initButtonsClickActions();
        InitCriterea();
        initComboboxes();
        initDefaultDateRange();
        poPurchasingController.PurchaseOrderGeneral().setTransactionStatus("E01234569");
        initTableDetail();
        initPrint();
        //user access: hide the buttons of the actions this user may not use (keys as in PurchaseOrderScreens)
        ScreenAccess.of(poApp, this)
                .action("PRINT", btnPrint)
                .apply();
    }

    private void initPrint() {
        if (data == null || data.isEmpty()) {
            Platform.runLater(() -> {
                btnPrint.setVisible(false);
                btnPrint.setManaged(false);
            });
        } else {
            Platform.runLater(() -> {
                btnPrint.setVisible(true);
                btnPrint.setManaged(true);
            });
        }
    }

    public void initComboboxes() {
        JFXUtil.setComboBoxItems(new JFXUtil.Pairs<>(Status, cmbStatus));
        JFXUtil.setComboBoxActionListener(comboBoxActionListener, cmbStatus);
        JFXUtil.initComboBoxCellDesignColor("#FF8201", cmbStatus);
        cmbStatus.getSelectionModel().select(0);
    }

    EventHandler<ActionEvent> comboBoxActionListener = JFXUtil.CmbActionListener(
            (cmbId, selectedIndex, selectedValue) -> {
                switch (cmbId) {

                    case "cmbStatus":
                        String transStat = getTranStatus((String) selectedValue);
                        poPurchasingController.PurchaseOrderGeneral().setTransactionStatus(String.valueOf(transStat));
                        loadTableMaster();
                        break;
                }
//                loadRecordMaster();
            }
    );

    private void initDefaultDateRange() {

        LocalDate currentDate = LocalDate.now();

        dpDateThru.setValue(currentDate);
        dpDateFrom.setValue(currentDate.minusMonths(1));

        dpDateFrom.setOnAction(datePickerActionListener);
        dpDateThru.setOnAction(datePickerActionListener);
    }

    EventHandler<ActionEvent> datePickerActionListener = event -> {

        DatePicker source = (DatePicker) event.getSource();

        if (dpDateFrom.getValue() == null || dpDateThru.getValue() == null) {
            ShowMessageFX.Warning(null,
                    "Please select both Date From and Date Thru.",
                    "Warning",
                    null);
            return;
        }

        if (dpDateThru.getValue().isBefore(dpDateFrom.getValue())) {

            ShowMessageFX.Warning(null,
                    "Date Thru cannot be earlier than Date From.",
                    "Warning",
                    null);

            // Reset Date Thru to current date
            dpDateThru.setValue(LocalDate.now());

            source.requestFocus();
            return;
        }

        loadTableMaster();
    };

    private String getTranStatus(String status) {
        switch (status) {
            case "ALL":
                return "E01234569";
            case "OPEN":
                return "0";
            case "CONFIRMED":
                return "1";
            case "PROCESSED":
                return "2";
            case "CANCELLED":
                return "3";
            case "VOID":
                return "4";
            case "APPROVED":
                return "5";
            case "POSTED":
                return "6";
            case "RETURNED":
                return "9";
            case "APPROVED+":
                return "E";
            default:
                return null;
        }
    }

    private void initButtonsClickActions() {
        List<Button> buttons = Arrays.asList(btnPrint, btnClose, btnRetrieve);
        buttons.forEach(button -> button.setOnAction(this::handleButtonAction));
    }

    private void handleButtonAction(ActionEvent event) {
        String lsButton = ((Button) event.getSource()).getId();
        switch (lsButton) {
            case "btnClose":
                if (ShowMessageFX.YesNo("Are you sure you want to close this form?", psFormName, null)) {
                    closeScreen(AnchorMain);
                }
                break;
            case "btnRetrieve":
                loadTableMaster();
                initPrint();
                break;
            case "btnPrint":
                poJSON = poPurchasingController.PurchaseOrderGeneral().printReports(isSummarized, data);
                if ("error".equals((String) poJSON.get("result"))) {
                    ShowMessageFX.Warning((String) poJSON.get("message"), psFormName, null);
                }
                break;
        }
    }

    private void InitCriterea() {
        TextField[] textFields = {
            tfCategory,
            tfBranch,
            tfDestination,
            tfSupplier
        };

        for (TextField tf : textFields) {
            tf.focusedProperty().addListener(txtField_Focus);
            tf.setOnKeyPressed(this::txtField_KeyPressed);
        }

        rbPresentation01.setSelected(isSummarized);
        rbPresentation02.setSelected(!isSummarized);
        initTableDetail();
        presentation.selectToggle(rbPresentation01);
        if (presentation != null) {
            presentation.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
                if (newVal == null) {
                    return;
                }
                RadioButton selected = (RadioButton) newVal;
                if (selected == rbPresentation01) {
                    isSummarized = true;
                    poPurchasingController.PurchaseOrderGeneral().Master().setSummarized(true);

                } else if (selected == rbPresentation02) {
                    isSummarized = false;
                    poPurchasingController.PurchaseOrderGeneral().Master().setSummarized(false);
                }

                clear();
                initTableDetail();
                initPrint();
            });
        }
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
        if (null != event.getCode()) {
            try {
                switch (event.getCode()) {
                    case TAB:
                        break;
                    case ENTER:
                    case F3:
                        switch (txtFieldID) {

                            case "tfCategory":
                                isSearching = true;

                                try {
                                    poJSON = poPurchasingController.PurchaseOrderGeneral().
                                            SearchCategoryReports(lsValue, false);

                                    if ("error".equals(poJSON.get("result"))) {
                                        return;
                                    }

                                    tfCategory.setText((String)poJSON.get("category"));
                                    searchCategory = (String)poJSON.get("categoryID");
                                    loadTableMaster();
                                } finally {
                                    isSearching = false;
                                }

                                break;
                            case "tfBranch":
                                isSearching = true;

                                try {
                                    poJSON = poPurchasingController.PurchaseOrderGeneral()
                                            .SearchBranchReports(lsValue, false);

                                    if ("error".equals(poJSON.get("result"))) {
                                        return;
                                    }

                                    tfBranch.setText((String)poJSON.get("branch"));
                                    searchBranch = (String)poJSON.get("branchID");
                                    loadTableMaster();
                                } finally {
                                    isSearching = false;
                                }

                                break;
                            case "tfDestination":
                                isSearching = true;

                                try {
                                    poJSON = poPurchasingController.PurchaseOrderGeneral()
                                            .SearchDestinationReports(lsValue, false);

                                    if ("error".equals(poJSON.get("result"))) {
                                        return;
                                    }

                                    tfDestination.setText((String)poJSON.get("destination"));
                                    searchDestination = (String)poJSON.get("destinationID");
                                    loadTableMaster();
                                } finally {
                                    isSearching = false;
                                }
                                break;
                            case "tfSupplier":
                                isSearching = true;

                                try {
                                    poJSON = poPurchasingController.PurchaseOrderGeneral()
                                            .SearchSupplierReports(lsValue, false);

                                    if ("error".equals(poJSON.get("result"))) {
                                        return;
                                    }

                                    tfSupplier.setText((String) poJSON.get("supplier"));
                                    searchSupplier = (String) poJSON.get("supplierID");
                                    loadTableMaster();
                                } finally {
                                    isSearching = false;
                                }
                                break;
                        }
                        break;
                    case UP:
                        break;
                    case DOWN:
                        break;
                    default:
                        break;
                }
            } catch (SQLException | GuanzonException | ExceptionInInitializerError ex) {
                Logger.getLogger(PurchaseOrderReportsController.class.getName()).log(Level.SEVERE, null, ex);
                ShowMessageFX.Error(ex.getMessage(), psFormName, null);
            }
        }
    }

    ChangeListener<Boolean> txtField_Focus = JFXUtil.FocusListener(TextField.class,
            (lsID, lsValue) -> {
                if (isSearching) {
                    return;
                }
//            try {
                /* Lost Focus */
                switch (lsID) {
                    case "tfCategory":
                        if(lsValue == null || lsValue.isEmpty()){
                            searchCategory = "";
                            loadTableMaster();
                        }
                        break;
                    case "tfBranch":
                        if(lsValue == null || lsValue.isEmpty()){
                            searchBranch = "";
                            loadTableMaster();
                        }
                        break;
                    case "tfDestination":
                        if(lsValue == null || lsValue.isEmpty()){
                            searchDestination = "";
                            loadTableMaster();
                        }
                        break;
                    case "tfSupplier":
                        if (lsValue == null || lsValue.isEmpty()) {
                            searchSupplier = "";
                            loadTableMaster();
                        }
                        break;
                }
            });

    private void initTableDetail() {

//        isSummarized = poPurchasingController.PurchaseOrderGeneral().Master().isSummarized();
        index01.setCellValueFactory(new PropertyValueFactory<>("index01"));
        index02.setCellValueFactory(new PropertyValueFactory<>("index02"));
        index03.setCellValueFactory(new PropertyValueFactory<>("index03"));
        index04.setCellValueFactory(new PropertyValueFactory<>("index04"));
        index05.setCellValueFactory(new PropertyValueFactory<>("index05"));
        index06.setCellValueFactory(new PropertyValueFactory<>("index06"));
        index07.setCellValueFactory(new PropertyValueFactory<>("index07"));
        index08.setCellValueFactory(new PropertyValueFactory<>("index08"));
        index09.setCellValueFactory(new PropertyValueFactory<>("index09"));
        index10.setCellValueFactory(new PropertyValueFactory<>("index10"));
        index11.setCellValueFactory(new PropertyValueFactory<>("index11"));
        index12.setCellValueFactory(new PropertyValueFactory<>("index12"));
        index13.setCellValueFactory(new PropertyValueFactory<>("index13"));
        index14.setCellValueFactory(new PropertyValueFactory<>("index14"));
        index15.setCellValueFactory(new PropertyValueFactory<>("index15"));
        index16.setCellValueFactory(new PropertyValueFactory<>("index16"));

        applyTableMode(isSummarized);

        //integsys used the internal TableHeaderRow to stop column dragging
        JFXUtil.keepColumnOrder(tblVwOrderDetails);
    }

    private void applyTableMode(boolean isSummarized) {

        if (isSummarized) {

            // SUMMARY MODE
            index02.setText("Supplier");
            index03.setText("Destination");
            index04.setText("Branch");
            index05.setText("Transaction No.");
            index06.setText("Reference No.");
            index07.setText("Date Trans");
            index08.setText("Category");
            index09.setText("Term");
            index10.setText("Status");
            index11.setText("Total");

            // 🔥 ALIGNMENT
            index02.setStyle("-fx-alignment: CENTER-LEFT;");
            index03.setStyle("-fx-alignment: CENTER-LEFT;");
            index04.setStyle("-fx-alignment: CENTER-LEFT;");
            index05.setStyle("-fx-alignment: CENTER-LEFT;");
            index06.setStyle("-fx-alignment: CENTER-LEFT;");
            index07.setStyle("-fx-alignment: CENTER;");
            index08.setStyle("-fx-alignment: CENTER-LEFT;");
            index09.setStyle("-fx-alignment: CENTER;");
            index10.setStyle("-fx-alignment: CENTER;");
            index11.setStyle("-fx-alignment: CENTER-RIGHT;"); // 💰 amount
//            index09.setPrefWidth(80);

            // HIDE UNUSED
            index12.setVisible(false);
            index13.setVisible(false);
            index14.setVisible(false);
            index15.setVisible(false);
            index16.setVisible(false);

        } else {


            // DETAIL MODE
            index02.setText("Supplier");
            index03.setText("Destination");
            index03.setText("Destination");
            index04.setText("Transaction No.");
            index05.setText("Date Trans.");
            index06.setText("Barrcode");
            index07.setText("Description");
            index08.setText("Brand");
            index09.setText("Model Code");
            index10.setText("Model Name");
            index11.setText("Color");
            index12.setText("Qty");
            index13.setText("Rcvd.");
            index14.setText("Canc.");
            index15.setText("Unit Price");
            index16.setText("Total");

            // 🔥 ALIGNMENT
            index02.setStyle("-fx-alignment: CENTER-LEFT;");
            index03.setStyle("-fx-alignment: CENTER-LEFT;");
            index04.setStyle("-fx-alignment: CENTER-LEFT;");
            index05.setStyle("-fx-alignment: CENTER;");
            index06.setStyle("-fx-alignment: CENTER-LEFT;");
            index07.setStyle("-fx-alignment: CENTER-LEFT;");
            index08.setStyle("-fx-alignment: CENTER-LEFT;");
            index09.setStyle("-fx-alignment: CENTER-LEFT;");
            index10.setStyle("-fx-alignment: CENTER-LEFT;");
            index11.setStyle("-fx-alignment: CENTER-LEFT;");
            index12.setStyle("-fx-alignment: CENTER;");
            index13.setStyle("-fx-alignment: CENTER;");
            index14.setStyle("-fx-alignment: CENTER;"); // 🔢 qty
            index15.setStyle("-fx-alignment: CENTER-RIGHT;"); // 💰 price
            index16.setStyle("-fx-alignment: CENTER-RIGHT;"); // 💰 total
            // SHOW
            index12.setVisible(true);
            index13.setVisible(true);
            index14.setVisible(true);
            index15.setVisible(true);
            index16.setVisible(true);
        }
    }

    private void loadTableMaster() {

        if (isLoading) {
            return;
        }

        isLoading = true;

        btnRetrieve.setDisable(true);

        ProgressIndicator progressIndicator = new ProgressIndicator();
        progressIndicator.setMaxHeight(50);
        progressIndicator.setStyle("-fx-progress-color: #FF8201;");

        StackPane loadingPane = new StackPane(progressIndicator);
        loadingPane.setAlignment(Pos.CENTER);

        tblVwOrderDetails.setPlaceholder(loadingPane);
        progressIndicator.setVisible(true);

        poJSON = new JSONObject();

        Task<Void> task = new Task<Void>() {
            @Override
            protected Void call() throws Exception {

                try {

                    ObservableList<ModelTableDetail> tempData
                            = FXCollections.observableArrayList();

                    if (data != null) {
                        data.clear();
                    }

                    if (isSummarized) {
                        poJSON = poPurchasingController.PurchaseOrderGeneral()
                                .RetriveSummaryReports(true,
                                        dpDateFrom.getValue(),
                                        dpDateThru.getValue(),
                                        searchBranch,
                                        searchDestination,
                                        searchSupplier,
                                        searchCategory);
                    } else {
                        poJSON = poPurchasingController.PurchaseOrderGeneral()
                                .RetriveSummaryDetailedReports(false,
                                        dpDateFrom.getValue(),
                                        dpDateThru.getValue(),
                                        searchBranch,
                                        searchDestination,
                                        searchSupplier,
                                        searchCategory);
                    }

                    if ("success".equals(poJSON.get("result"))) {

                        data = (JSONArray) poJSON.get("data");

                        for (int i = 0; i < data.size(); i++) {

                            JSONObject obj = (JSONObject) data.get(i);

                            if (isSummarized) {
                                tempData.add(new ModelTableDetail(
                                        String.valueOf(i + 1),
                                        obj.get("Supplier") == null ? "" : obj.get("Supplier").toString(),
                                        obj.get("Destination") == null ? "" : obj.get("Destination").toString(),
                                        obj.get("Branch") == null ? "" : obj.get("Branch").toString(),
                                        obj.get("sTransNox") == null ? "" : obj.get("sTransNox").toString(),
                                        obj.get("sReferNox") == null ? "" : obj.get("sReferNox").toString(),
                                        obj.get("dTransact") == null ? "" : obj.get("dTransact").toString(),
                                        obj.get("Category") == null ? "" : obj.get("Category").toString(),
                                        obj.get("Term") == null ? "" : obj.get("Term").toString(),
                                        obj.get("cTranStat") == null ? "" : obj.get("cTranStat").toString(),
                                        obj.get("Total") == null ? "" : CustomCommonUtil.setIntegerValueToDecimalFormat(Double.parseDouble(obj.get("Total").toString()), true)

                                ));
                            } else {
                                tempData.add(new ModelTableDetail(
                                        String.valueOf(i + 1),
                                        obj.get("Supplier") == null ? "" : obj.get("Supplier").toString(),
                                        obj.get("Destination") == null ? "" : obj.get("Destination").toString(),
                                        obj.get("sTransNox") == null ? "" : obj.get("sTransNox").toString(),
                                        obj.get("dTransact") == null ? "" : obj.get("dTransact").toString(),
                                        obj.get("sBarCodex") == null ? "" : obj.get("sBarCodex").toString(),
                                        obj.get("Description") == null ? "" : obj.get("Description").toString(),
                                        obj.get("Brand") == null ? "" : obj.get("Brand").toString(),
                                        obj.get("ModelCode") == null ? "" : obj.get("ModelCode").toString(),
                                        obj.get("ModelName") == null ? "" : obj.get("ModelName").toString(),
                                        obj.get("Color") == null ? "" : obj.get("Color").toString(),
                                        obj.get("Quantity") == null ? "" : obj.get("Quantity").toString(),
                                        obj.get("nReceived") == null ? "" : obj.get("nReceived").toString(),
                                        obj.get("nCancelld") == null ? "" : obj.get("nCancelld").toString(),
                                        obj.get("UnitPrice") == null ? ""
                                                : CustomCommonUtil.setIntegerValueToDecimalFormat(
                                                Double.parseDouble(obj.get("UnitPrice").toString()), true),
                                        obj.get("Total") == null ? ""
                                                : CustomCommonUtil.setIntegerValueToDecimalFormat(
                                                Double.parseDouble(obj.get("Total").toString()), true)
                                ));
                            }
                        }
                    }

                    Platform.runLater(() -> {

                        detail_data.setAll(tempData);

                        if (detail_data.isEmpty()) {
                            tblVwOrderDetails.setPlaceholder(
                                    new Label("NO RECORD TO LOAD"));
                        }

                        tblVwOrderDetails.setItems(detail_data);
                    });

                } catch (Exception ex) {
                    Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex);
                }

                return null;
            }

            @Override
            protected void succeeded() {

                isLoading = false;

                progressIndicator.setVisible(false);
                btnRetrieve.setDisable(false);

                initPrint();

                if (detail_data.isEmpty()) {
                    tblVwOrderDetails.setPlaceholder(
                            new Label("NO RECORD TO LOAD"));

                    ShowMessageFX.Warning(
                            "NO RECORD TO LOAD.",
                            psFormName,
                            null);
                }

                setupPagination();
            }

            @Override
            protected void failed() {

                isLoading = false;

                progressIndicator.setVisible(false);
                btnRetrieve.setDisable(false);

                if (getException() != null) {
                    Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, getException());
                }
            }
        };

        Platform.runLater(task); //integsys ran it in a background thread, which raced with the screen on the same models
    }
    private void setupPagination() {

    if (detail_data == null || detail_data.isEmpty()) {
        pagination.setPageCount(0);
        pagination.setPageFactory(null);

        tblVwOrderDetails.setItems(FXCollections.observableArrayList());
        tblVwOrderDetails.setPlaceholder(new Label("NO RECORD TO LOAD"));
        return;
    }

    int pageCount = (int) Math.ceil(detail_data.size() * 1.0 / ROWS_PER_PAGE);

    pagination.setPageCount(pageCount);
    pagination.setCurrentPageIndex(0);
    pagination.setPageFactory(this::createPage);
}
    
    private Node createPage(int pageIndex) {

        if (detail_data == null || detail_data.isEmpty()) {
            tblVwOrderDetails.setItems(FXCollections.observableArrayList());
            return new StackPane();
        }

        int fromIndex = pageIndex * ROWS_PER_PAGE;
        int toIndex = Math.min(fromIndex + ROWS_PER_PAGE, detail_data.size());

        ObservableList<ModelTableDetail> pageData
                = FXCollections.observableArrayList(detail_data.subList(fromIndex, toIndex));

        tblVwOrderDetails.setItems(pageData);

        return new StackPane(); // prevents layout re-render/flicker
    }
    private void clear() {

        tfBranch.clear();
        tfCategory.clear();
        tfDestination.clear();
        tfSupplier.clear();

        searchBranch = "";
        searchCategory = "";
        searchDestination = "";
        searchSupplier = "";

        cmbStatus.getSelectionModel().select(0);

        initDefaultDateRange();

        // reset data source
        detail_data = FXCollections.observableArrayList();
        data = null; 

        // 🔥 STEP 1: clear table FIRST (break binding)
        tblVwOrderDetails.getItems().clear();
        tblVwOrderDetails.refresh();
        tblVwOrderDetails.setPlaceholder(new Label("NO RECORD TO LOAD"));

        // 🔥 STEP 2: fully detach pagination BEFORE resetting
        pagination.setPageFactory(null);
        pagination.setPageCount(1);
        pagination.setCurrentPageIndex(1);

        // 🔥 STEP 3: force JavaFX layout refresh (IMPORTANT FIX)
        Platform.runLater(() -> {
            pagination.applyCss();
            pagination.layout();
        });
        
    }

}
