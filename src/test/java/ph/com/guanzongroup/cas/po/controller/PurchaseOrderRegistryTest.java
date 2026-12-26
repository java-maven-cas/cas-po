package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import ph.com.guanzongroup.cas.po.status.POStatus;
import ph.com.guanzongroup.cas.po.status.PurchaseOrderStatus;
import ph.com.guanzongroup.cas.po.validator.PurchaseOrder_General;
import ph.com.guanzongroup.cas.po.validator.PurchaseOrder_MC;
import ph.com.guanzongroup.cas.po.validator.PurchaseOrder_MP;
import ph.com.guanzongroup.cas.po.validator.PurchaseOrder_Vehicle;
import org.junit.Test;

/**
 * Industry routing (WI-0020 Phase A): industry codes from the live Industry
 * table (APR-0009), Motorcycle, Mobile Phone and Vehicle (Auto Group 02 / 05 / 06, 2026-12-11) registered, every other industry on General.
 */
public class PurchaseOrderRegistryTest {

    @Test
    public void industryCodes_matchTheLiveIndustryTable() {
        assertEquals("00", PurchaseOrderStatus.IndustryCode.MOBILEPHONE);
        assertEquals("01", PurchaseOrderStatus.IndustryCode.MOTORCYCLE);
        assertEquals("02", PurchaseOrderStatus.IndustryCode.AUTO_GROUP_HONDA);
        assertEquals("03", PurchaseOrderStatus.IndustryCode.HOSPITALITY);
        assertEquals("04", PurchaseOrderStatus.IndustryCode.PEDRITOS);
        assertEquals("05", PurchaseOrderStatus.IndustryCode.AUTO_GROUP_NISSAN);
        assertEquals("06", PurchaseOrderStatus.IndustryCode.AUTO_GROUP_ANY);
        assertEquals("07", PurchaseOrderStatus.IndustryCode.GUANZON_SERVICE_OFFICE);
        assertEquals("08", PurchaseOrderStatus.IndustryCode.MAIN_OFFICE);
        assertEquals("09", PurchaseOrderStatus.IndustryCode.GENERAL);
        assertEquals("10", PurchaseOrderStatus.IndustryCode.ENGINEERING);
        assertEquals("11", PurchaseOrderStatus.IndustryCode.APPLIANCES); //deploy step 10
        assertEquals(PurchaseOrderStatus.IndustryCode.MOTORCYCLE, PurchaseOrderRegistry.IndustryCode.MOTORCYCLE);
        assertEquals(PurchaseOrderStatus.IndustryCode.MOBILEPHONE, PurchaseOrderRegistry.IndustryCode.MOBILE_PHONE);
        assertEquals("02", PurchaseOrderRegistry.IndustryCode.VEHICLE_HONDA);
        assertEquals("05", PurchaseOrderRegistry.IndustryCode.VEHICLE_NISSAN);
        assertEquals("06", PurchaseOrderRegistry.IndustryCode.VEHICLE_ANY);
    }

    @Test
    public void motorcycle_hasItsOwnControllerAndRules() {
        assertTrue(PurchaseOrderRegistry.isRegistered("01"));
        PurchaseOrder loPO = PurchaseOrderRegistry.create("01");
        assertTrue(loPO instanceof PurchaseOrderMC);
        assertTrue(loPO.createValidator() instanceof PurchaseOrder_MC);
    }

    @Test
    public void mobilePhone_hasItsOwnControllerAndRules() {
        assertTrue(PurchaseOrderRegistry.isRegistered("00"));
        PurchaseOrder loPO = PurchaseOrderRegistry.create("00");
        assertTrue(loPO instanceof PurchaseOrderMP);
        assertTrue(loPO.createValidator() instanceof PurchaseOrder_MP);
        //the screens use it too (it is General-based, like Motorcycle)
        assertTrue(PurchaseOrderRegistry.createGeneral("00") instanceof PurchaseOrderMP);
    }

    @Test
    public void vehicle_allThreeAutoGroupsShareOneControllerAndRules() {
        for (String lsIndustry : new String[]{"02", "05", "06"}) {
            assertTrue("industry " + lsIndustry, PurchaseOrderRegistry.isRegistered(lsIndustry));
            PurchaseOrder loPO = PurchaseOrderRegistry.create(lsIndustry);
            assertEquals("industry " + lsIndustry, PurchaseOrderVehicle.class, loPO.getClass());
            assertEquals(PurchaseOrder_Vehicle.class, loPO.createValidator().getClass());
            //Motorcycle behaviour: no self-approval, first line's brand on new lines
            assertTrue(loPO instanceof PurchaseOrderMC);
            assertFalse(((PurchaseOrderMC) loPO).isSelfApprovalAllowed());
            assertTrue(PurchaseOrderRegistry.createGeneral(lsIndustry) instanceof PurchaseOrderVehicle);
        }
    }

    @Test
    public void otherIndustries_useGeneral() {
        //11 Appliances: General until its rules are decided (PurchaseOrderAppliance is a skeleton)
        for (String lsIndustry : new String[]{"03", "04", "09", "10", "11", "", null}) {
            assertFalse("industry " + lsIndustry, PurchaseOrderRegistry.isRegistered(lsIndustry));
            PurchaseOrder loPO = PurchaseOrderRegistry.create(lsIndustry);
            assertEquals("industry " + lsIndustry, PurchaseOrderGeneral.class, loPO.getClass());
            assertEquals(PurchaseOrder_General.class, loPO.createValidator().getClass());
        }
    }

    @Test
    public void screens_getTheIndustryControllerWhenItIsGeneralBased() {
        assertTrue(PurchaseOrderRegistry.createGeneral("01") instanceof PurchaseOrderMC);
        assertEquals(PurchaseOrderGeneral.class, PurchaseOrderRegistry.createGeneral("09").getClass());
        assertEquals(PurchaseOrderGeneral.class, PurchaseOrderRegistry.createGeneral(null).getClass());
    }

    @Test
    public void paidStatus_isCodeSeven() {
        assertEquals("7", PurchaseOrderStatus.PAID);
        assertEquals(POStatus.PAID, POStatus.of("7"));
        assertEquals("PAID", POStatus.label("7"));
        assertEquals("G", POStatus.PAID.getPendingCode());
    }
}
