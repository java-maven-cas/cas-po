package ph.com.guanzongroup.cas.po.validator;

/**
 * PO Cancellation rules for General purchases and any industry without its
 * own: the shared rules without the industry check (commented out in
 * cas-purchasing's POCancellation_General; its other rules were the same as
 * the industry copies).
 */
public class POCancellation_General extends POCancellationValidator {

    @Override
    protected boolean checksIndustry() {
        return false;
    }
}
