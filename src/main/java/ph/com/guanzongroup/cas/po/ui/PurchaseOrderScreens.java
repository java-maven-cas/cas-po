package ph.com.guanzongroup.cas.po.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenAction;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenEntry;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenProvider;

/**
 * The screens cas-po offers to cas-app.
 *
 * <p>
 * Registered in
 * {@code META-INF/services/ph.com.guanzongroup.appdriver.agent.screen.ScreenProvider}.
 * The menu keys are the integsys controllers the existing menu rows
 * (xxxSysMenuOthers.sObjectNm) point to, so the same menu opens the old
 * screens in integsys and the new ones in cas-app; the menu tables do not
 * change.</p>
 *
 * <p>
 * To move another menu item to cas-po, add its line here.</p>
 *
 * <p>
 * The actions are the buttons user access can allow or deny (cas-security's
 * User Access screen); each screen hides the denied ones with ScreenAccess in
 * initialize(). Keep the keys the same in both places.</p>
 */
public class PurchaseOrderScreens implements ScreenProvider {

    private static final String VIEWS = "/ph/com/guanzongroup/cas/po/ui/";
    private static final String INTEGSYS = "ph.com.guanzongroup.integsys.views.";

    @Override
    public String getModule() {
        return "cas-po";
    }

    @Override
    public List<ScreenEntry> getScreens() {
        List<ScreenEntry> laScreens = new ArrayList<>(generalScreens());
        laScreens.addAll(industryScreens());
        return laScreens;
    }

    private static ScreenAction[] entryActions() {
        return new ScreenAction[]{ScreenAction.of("NEW", "New"),
            ScreenAction.of("UPDATE", "Update"),
            ScreenAction.of("VOID", "Void"),
            ScreenAction.of("PRINT", "Print"),
            ScreenAction.of("ATTACH", "Add / remove attachments")};
    }

    private static ScreenAction[] confirmationActions() {
        return new ScreenAction[]{ScreenAction.of("UPDATE", "Update"),
            ScreenAction.of("CONFIRM", "Confirm"),
            ScreenAction.of("RETURN", "Return"),
            ScreenAction.of("VOID", "Void"),
            ScreenAction.of("PRINT", "Print"),
            ScreenAction.of("ATTACH", "Add / remove attachments")};
    }

    private static ScreenAction[] approvalActions() {
        return new ScreenAction[]{ScreenAction.of("UPDATE", "Update"),
            ScreenAction.of("APPROVE", "Approve"),
            ScreenAction.of("DISAPPROVE", "Disapprove"),
            ScreenAction.of("RETURN", "Return"),
            ScreenAction.of("VOID", "Void"),
            ScreenAction.of("PRINT", "Print")};
    }

    private static ScreenAction[] historyActions() {
        return new ScreenAction[]{ScreenAction.of("PRINT", "Print"),
            ScreenAction.of("RECEIVE", "Receive (forward to Purchase Receiving)"),
            ScreenAction.of("ATTACH", "Add / remove attachments")};
    }

    /** integsys menu objects of one PO step for some industries, e.g. PurchaseOrder_EntryMCController. */
    private static String[] keys(String fsStep, String... faIndustries) {
        String[] laKeys = new String[faIndustries.length];
        for (int lnCtr = 0; lnCtr < faIndustries.length; lnCtr++) {
            laKeys[lnCtr] = INTEGSYS + "PurchaseOrder_" + fsStep + faIndustries[lnCtr] + "Controller";
        }
        return laKeys;
    }

    /**
     * The industries' PO screens (integsys PurchaseOrder_EntryMC, _ConfirmationLP,
     * ...): the General screens with the industry's {@link PurchaseOrderProfile}.
     * The system monitor still opens POs in the General History screen.
     */
    private static List<ScreenEntry> industryScreens() {
        List<ScreenEntry> laScreens = new ArrayList<>();
        //SP Car, SP MC, Monarch Hospitality
        String[] laSpareParts = {"SPCar", "SPMC", "MonarchHospitality"};
        laScreens.add(ScreenEntry.of(PurchaseOrderIndustryScreens.EntrySpareParts.class, VIEWS + "PurchaseOrderGeneral_Entry.fxml", keys("Entry", laSpareParts)).withActions(entryActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderIndustryScreens.ConfirmationSpareParts.class, VIEWS + "PurchaseOrderGeneral_Confirmation.fxml", keys("Confirmation", laSpareParts)).withActions(confirmationActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderIndustryScreens.ApprovalSpareParts.class, VIEWS + "PurchaseOrder_Approval.fxml", keys("Approval", laSpareParts)).withActions(approvalActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderIndustryScreens.HistorySpareParts.class, VIEWS + "PurchaseOrderGeneral_History.fxml", keys("History", laSpareParts)).withActions(historyActions()));
        //MC: own screens and layouts (WI-0020, owner decision 2026-12-08: text field sizes and design differ per industry)
        laScreens.add(ScreenEntry.of(PurchaseOrderMC_EntryController.class, VIEWS + "PurchaseOrderMC_Entry.fxml", keys("Entry", "MC")).withActions(entryActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderMC_ConfirmationController.class, VIEWS + "PurchaseOrderMC_Confirmation.fxml", keys("Confirmation", "MC")).withActions(confirmationActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderMC_ApprovalController.class, VIEWS + "PurchaseOrderMC_Approval.fxml", keys("Approval", "MC")).withActions(approvalActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderMC_HistoryController.class, VIEWS + "PurchaseOrderMC_History.fxml", keys("History", "MC")).withActions(historyActions()));
        //Vehicle (Car; Auto Group 02 / 05 / 06): own screens and layouts with Pre-Owned (WI-0020 Vehicle phase, owner 2026-12-11)
        laScreens.add(ScreenEntry.of(PurchaseOrderVehicle_EntryController.class, VIEWS + "PurchaseOrderVehicle_Entry.fxml", keys("Entry", "Car")).withActions(entryActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderVehicle_ConfirmationController.class, VIEWS + "PurchaseOrderVehicle_Confirmation.fxml", keys("Confirmation", "Car")).withActions(confirmationActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderVehicle_ApprovalController.class, VIEWS + "PurchaseOrderVehicle_Approval.fxml", keys("Approval", "Car")).withActions(approvalActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderVehicle_HistoryController.class, VIEWS + "PurchaseOrderVehicle_History.fxml", keys("History", "Car")).withActions(historyActions()));
        //MP: own screens and layouts, with the bundle / promo information (WI-0020 MP phase, owner 2026-12-11)
        laScreens.add(ScreenEntry.of(PurchaseOrderMP_EntryController.class, VIEWS + "PurchaseOrderMP_Entry.fxml", keys("Entry", "MP")).withActions(entryActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderMP_ConfirmationController.class, VIEWS + "PurchaseOrderMP_Confirmation.fxml", keys("Confirmation", "MP")).withActions(confirmationActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderMP_ApprovalController.class, VIEWS + "PurchaseOrderMP_Approval.fxml", keys("Approval", "MP")).withActions(approvalActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderMP_HistoryController.class, VIEWS + "PurchaseOrderMP_History.fxml", keys("History", "MP")).withActions(historyActions()));
        //Appliances: a separate industry (owner 2026-12-11, PO-ISS-04) on the shared barcode screens until its own phase
        String[] laUnitsBarcode = {"Appliances"};
        laScreens.add(ScreenEntry.of(PurchaseOrderIndustryScreens.EntryUnitsBarcode.class, VIEWS + "PurchaseOrderGeneral_Entry.fxml", keys("Entry", laUnitsBarcode)).withActions(entryActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderIndustryScreens.ConfirmationUnitsBarcode.class, VIEWS + "PurchaseOrderGeneral_Confirmation.fxml", keys("Confirmation", laUnitsBarcode)).withActions(confirmationActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderIndustryScreens.ApprovalUnitsBarcode.class, VIEWS + "PurchaseOrder_Approval.fxml", keys("Approval", laUnitsBarcode)).withActions(approvalActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderIndustryScreens.HistoryUnitsBarcode.class, VIEWS + "PurchaseOrderGeneral_History.fxml", keys("History", laUnitsBarcode)).withActions(historyActions()));
        //LP, Monarch Food
        String[] laFood = {"LP", "MonarchFood"};
        laScreens.add(ScreenEntry.of(PurchaseOrderIndustryScreens.EntryFood.class, VIEWS + "PurchaseOrderGeneral_Entry.fxml", keys("Entry", laFood)).withActions(entryActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderIndustryScreens.ConfirmationFood.class, VIEWS + "PurchaseOrderGeneral_Confirmation.fxml", keys("Confirmation", laFood)).withActions(confirmationActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderIndustryScreens.ApprovalFood.class, VIEWS + "PurchaseOrder_Approval.fxml", keys("Approval", laFood)).withActions(approvalActions()));
        laScreens.add(ScreenEntry.of(PurchaseOrderIndustryScreens.HistoryFood.class, VIEWS + "PurchaseOrderGeneral_History.fxml", keys("History", laFood)).withActions(historyActions()));
        return laScreens;
    }

    private static List<ScreenEntry> generalScreens() {
        return Arrays.asList(
                ScreenEntry.of(PurchaseOrderGeneral_EntryController.class,
                        VIEWS + "PurchaseOrderGeneral_Entry.fxml",
                        INTEGSYS + "PurchaseOrder_EntryController")
                        .withActions(ScreenAction.of("NEW", "New"),
                                ScreenAction.of("UPDATE", "Update"),
                                ScreenAction.of("VOID", "Void"),
                                ScreenAction.of("PRINT", "Print"),
                                ScreenAction.of("ATTACH", "Add / remove attachments")),
                ScreenEntry.of(PurchaseOrderGeneral_ConfirmationController.class,
                        VIEWS + "PurchaseOrderGeneral_Confirmation.fxml",
                        INTEGSYS + "PurchaseOrder_ConfirmationController")
                        .withActions(ScreenAction.of("UPDATE", "Update"),
                                ScreenAction.of("CONFIRM", "Confirm"),
                                ScreenAction.of("RETURN", "Return"),
                                ScreenAction.of("VOID", "Void"),
                                ScreenAction.of("PRINT", "Print"),
                                ScreenAction.of("ATTACH", "Add / remove attachments")),
                ScreenEntry.of(PurchaseOrderGeneral_HistoryController.class,
                        VIEWS + "PurchaseOrderGeneral_History.fxml",
                        INTEGSYS + "PurchaseOrder_HistoryController")
                        .withActions(ScreenAction.of("PRINT", "Print"),
                                ScreenAction.of("RECEIVE", "Receive (forward to Purchase Receiving)"),
                                ScreenAction.of("ATTACH", "Add / remove attachments"))
                        //a PO picked in the system monitor opens here (retrieveBySystemMonitor)
                        .withMonitors("Undelivered Purchase Order"),
                //PO approval (approves confirmed POs) and the PO reports
                ScreenEntry.of(PurchaseOrder_ApprovalController.class,
                        VIEWS + "PurchaseOrder_Approval.fxml",
                        INTEGSYS + "PurchaseOrder_ApprovalController")
                        .withActions(ScreenAction.of("UPDATE", "Update"),
                                ScreenAction.of("APPROVE", "Approve"),
                                ScreenAction.of("DISAPPROVE", "Disapprove"),
                                ScreenAction.of("RETURN", "Return"),
                                ScreenAction.of("VOID", "Void"),
                                ScreenAction.of("PRINT", "Print")),
                ScreenEntry.of(PurchaseOrderReportsController.class,
                        VIEWS + "PurchaseOrderReports.fxml",
                        INTEGSYS + "PurchaseOrderReportsController")
                        .withActions(ScreenAction.of("PRINT", "Print")),
                //PO cancellation (cancels the undelivered quantity of approved POs)
                ScreenEntry.of(POCancellation_EntryController.class,
                        VIEWS + "POCancellation_Entry.fxml",
                        INTEGSYS + "POCancellation_EntryController",
                        INTEGSYS + "POCancellation_EntryControllerCar_SP", INTEGSYS + "POCancellation_EntryControllerLP_Food", INTEGSYS + "POCancellation_EntryControllerMC_SP", INTEGSYS + "POCancellation_EntryControllerMonarch_Food")
                        .withActions(ScreenAction.of("NEW", "New"),
                                ScreenAction.of("UPDATE", "Update")),
                ScreenEntry.of(POCancellation_ConfirmationController.class,
                        VIEWS + "POCancellation_Confirmation.fxml",
                        INTEGSYS + "POCancellation_ConfirmationController",
                        INTEGSYS + "POCancellation_ConfirmationControllerCar_SP", INTEGSYS + "POCancellation_ConfirmationControllerLP_Food", INTEGSYS + "POCancellation_ConfirmationControllerMC_SP", INTEGSYS + "POCancellation_ConfirmationControllerMonarch_Food")
                        .withActions(ScreenAction.of("UPDATE", "Update"),
                                ScreenAction.of("CONFIRM", "Confirm"),
                                ScreenAction.of("VOID", "Void"),
                                ScreenAction.of("PRINT", "Print")),
                //the units' PO cancellation (integsys POCancellation_EntryControllerAppliance / Car / MC / MP, one screen);
                //SP Car, SP MC, LP and Monarch Food's copies matched the General screens above
                ScreenEntry.of(POCancellation_EntryControllerAppliance.class,
                        VIEWS + "POCancellation_EntryAppliance.fxml",
                        INTEGSYS + "POCancellation_EntryControllerAppliance", INTEGSYS + "POCancellation_EntryControllerCar", INTEGSYS + "POCancellation_EntryControllerMC", INTEGSYS + "POCancellation_EntryControllerMP")
                        .withActions(ScreenAction.of("NEW", "New"),
                                ScreenAction.of("UPDATE", "Update")),
                ScreenEntry.of(POCancellation_ConfirmationControllerCar.class,
                        VIEWS + "POCancellation_ConfirmationCar.fxml",
                        INTEGSYS + "POCancellation_ConfirmationControllerAppliance", INTEGSYS + "POCancellation_ConfirmationControllerCar", INTEGSYS + "POCancellation_ConfirmationControllerMC", INTEGSYS + "POCancellation_ConfirmationControllerMP")
                        .withActions(ScreenAction.of("UPDATE", "Update"),
                                ScreenAction.of("CONFIRM", "Confirm"),
                                ScreenAction.of("VOID", "Void"),
                                ScreenAction.of("PRINT", "Print")),
                ScreenEntry.of(POCancellation_HistoryControllerAppliance.class,
                        VIEWS + "POCancellation_HistoryAppliance.fxml",
                        INTEGSYS + "POCancellation_HistoryControllerAppliance", INTEGSYS + "POCancellation_HistoryControllerCar", INTEGSYS + "POCancellation_HistoryControllerMC", INTEGSYS + "POCancellation_HistoryControllerMP")
                        .withActions(ScreenAction.of("PRINT", "Print")),
                ScreenEntry.of(POCancellation_HistoryController.class,
                        VIEWS + "POCancellation_History.fxml",
                        INTEGSYS + "POCancellation_HistoryController",
                        INTEGSYS + "POCancellation_HistoryControllerCar_SP", INTEGSYS + "POCancellation_HistoryControllerLP_Food", INTEGSYS + "POCancellation_HistoryControllerMC_SP", INTEGSYS + "POCancellation_HistoryControllerMonarch_Food")
                        .withActions(ScreenAction.of("PRINT", "Print")),
                //WI-0024 slice 4: the PO cancellation reports (Others > Reports; menu WI-0024-01-report-menu.sql)
                ScreenEntry.of(POCancellationReportController.class,
                        VIEWS + "POCancellationReport.fxml",
                        INTEGSYS + "POCancellationReportController")
                        .withActions(ScreenAction.of("PRINT", "Print")));
    }
}
