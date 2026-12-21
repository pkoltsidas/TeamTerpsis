package gr.team.app.audit;

import gr.team.app.model.Payment;
import org.slf4j.MDC;

import java.util.List;

/**
 * Τα στοιχεία της πληρωμής που χειρίζεται το τρέχον αίτημα, στο MDC: τα παίρνουν αυτόματα οι εγγραφές
 * του audit και οι γραμμές του logs/payments.log. Τα καθαρίζει το {@link PaymentAuditFilter} στο τέλος.
 */
public final class PaymentMdc {

    public static final String CORRELATION_ID = "correlationId";
    public static final String PAYMENT_ID = "paymentId";
    public static final String ORDER_CODE = "orderCode";
    public static final String TRANSACTION_ID = "transactionId";
    public static final String USER_ID = "userId";
    public static final String USER_EMAIL = "userEmail";

    static final List<String> KEYS = List.of(CORRELATION_ID, PAYMENT_ID, ORDER_CODE, TRANSACTION_ID, USER_ID, USER_EMAIL);

    private PaymentMdc() { }

    public static void payment(Payment p) {
        put(PAYMENT_ID, p.getId());
        if (p.getOrderCode() != null) put(ORDER_CODE, String.valueOf(p.getOrderCode()));
        if (p.getTransactionId() != null) put(TRANSACTION_ID, p.getTransactionId());
        put(USER_ID, p.getUserId());
        put(USER_EMAIL, p.getUserEmail());
    }

    public static void orderCode(Long orderCode) {
        if (orderCode != null) put(ORDER_CODE, String.valueOf(orderCode));
    }

    public static void transactionId(String transactionId) {
        put(TRANSACTION_ID, transactionId);
    }

    public static void userEmail(String email) {
        put(USER_EMAIL, email);
    }

    static void clear() {
        KEYS.forEach(MDC::remove);
    }

    private static void put(String key, String value) {
        if (value != null) MDC.put(key, value);
    }
}
