package ph.com.guanzongroup.cas.po.controller;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import ph.com.guanzongroup.appdriver.agent.services.Model;
import ph.com.guanzongroup.cas.invx.model.Model_Inventory;
import ph.com.guanzongroup.cas.po.model.Model_PO_Detail;
import org.junit.Before;
import org.junit.Test;

/** Motorcycle: a new line starts with the first line's brand (owner 2026-12-10). */
public class PurchaseOrderMCBrandDefaultTest {

    private PurchaseOrderMC po;
    private Model_PO_Detail first;
    private Model_PO_Detail added;

    @Before
    public void setUp() {
        po = new PurchaseOrderMC();
        first = mock(Model_PO_Detail.class);
        added = mock(Model_PO_Detail.class);
        po.paDetail = new ArrayList<Model>();
        po.paDetail.add(first);
        po.paDetail.add(added);
    }

    @Test
    public void newLineGetsTheFirstLinesBrand() {
        when(first.getBrandId()).thenReturn("B01");
        po.prepareNewDetail(added);
        verify(added).setBrandId("B01");
    }

    @Test
    public void aSavedFirstLineGivesItsItemsBrand() throws Exception {
        when(first.getStockID()).thenReturn("S1");
        Model_Inventory loItem = mock(Model_Inventory.class);
        when(loItem.getBrandId()).thenReturn("B02");
        when(first.Inventory()).thenReturn(loItem);
        po.prepareNewDetail(added);
        verify(added).setBrandId("B02");
    }

    @Test
    public void aBrandAlreadyOnTheLineIsKept() {
        when(first.getBrandId()).thenReturn("B01");
        when(added.getBrandId()).thenReturn("B09");
        po.prepareNewDetail(added);
        verify(added, never()).setBrandId(anyString());
    }

    @Test
    public void noBrandOnTheFirstLineMeansNone() {
        po.prepareNewDetail(added);
        verify(added, never()).setBrandId(anyString());
    }

    @Test
    public void sparePartsScreens_switchItOff() {
        //barcode-only entry has no Brand field, and the item searches are limited to the line's brand
        when(first.getBrandId()).thenReturn("B01");
        po.setBrandOnNewLines(false);
        po.prepareNewDetail(added);
        verify(added, never()).setBrandId(anyString());
    }

    @Test
    public void vehicleDefaultsLikeMotorcycle() {
        PurchaseOrderVehicle loVehicle = new PurchaseOrderVehicle();
        loVehicle.paDetail = new ArrayList<Model>();
        loVehicle.paDetail.add(first);
        loVehicle.paDetail.add(added);
        when(first.getBrandId()).thenReturn("ZZVH001");
        loVehicle.prepareNewDetail(added);
        verify(added).setBrandId("ZZVH001");
    }

    @Test
    public void generalInventoryDoesNotDefault() {
        PurchaseOrderGeneral loGeneral = new PurchaseOrderGeneral();
        loGeneral.paDetail = new ArrayList<Model>();
        loGeneral.paDetail.add(first);
        loGeneral.paDetail.add(added);
        when(first.getBrandId()).thenReturn("B01");
        loGeneral.prepareNewDetail(added);
        verify(added, never()).setBrandId(anyString());
    }
}
