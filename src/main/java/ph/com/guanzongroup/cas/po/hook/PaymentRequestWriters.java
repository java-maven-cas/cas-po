package ph.com.guanzongroup.cas.po.hook;

import java.util.Iterator;
import java.util.ServiceLoader;

/** Finds the registered {@link PaymentRequestWriter} (ServiceLoader). */
public final class PaymentRequestWriters {

    private PaymentRequestWriters() {
    }

    /** The first registered writer; null when none is registered. */
    public static PaymentRequestWriter registered() {
        Iterator<PaymentRequestWriter> loWriters = ServiceLoader.load(PaymentRequestWriter.class).iterator();
        return loWriters.hasNext() ? loWriters.next() : null;
    }
}
