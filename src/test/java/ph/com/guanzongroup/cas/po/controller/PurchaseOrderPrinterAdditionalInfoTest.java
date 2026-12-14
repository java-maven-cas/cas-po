package ph.com.guanzongroup.cas.po.controller;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Bundle / promo information on the PO printout (PO-BR-030, WI-0020 MP
 * phase): printed after the description when the line has it, nothing added
 * otherwise (every other industry's printout stays as it was).
 */
public class PurchaseOrderPrinterAdditionalInfoTest {

    @Test
    public void filledInformation_followsTheDescription() {
        assertEquals("Galaxy A15 128GB - Bundle / Promo: free case and screen guard",
                PurchaseOrderPrinter.withAdditionalInfo("Galaxy A15 128GB", "  free case and screen guard "));
    }

    @Test
    public void noInformation_leavesTheDescriptionAsItWas() {
        assertEquals("Galaxy A15 128GB", PurchaseOrderPrinter.withAdditionalInfo("Galaxy A15 128GB", ""));
        assertEquals("Galaxy A15 128GB", PurchaseOrderPrinter.withAdditionalInfo("Galaxy A15 128GB", "   "));
        assertEquals("Galaxy A15 128GB", PurchaseOrderPrinter.withAdditionalInfo("Galaxy A15 128GB", null));
    }
}
