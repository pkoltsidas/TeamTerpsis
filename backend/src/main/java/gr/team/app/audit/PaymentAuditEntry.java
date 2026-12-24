package gr.team.app.audit;

import gr.team.app.enums.AuditDirection;
import gr.team.app.enums.AuditKind;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Μία εγγραφή στο ημερολόγιο πληρωμών (MongoDB, collection {@code payment_audit}).
 * Τα body αποθηκεύονται ως έγγραφο όταν είναι JSON, αλλιώς ως κείμενο. Πριν αποθηκευτεί περνάει πάντα από
 * τον {@link AuditRedactor}: κανένα μυστικό (token, κλειδί, κωδικός) δεν φτάνει στη Mongo ή στο αρχείο.
 * <p>
 * Είναι μεταβλητή όσο κρατιέται στη μνήμη του αιτήματος (π.χ. το outcome μπαίνει στο τέλος)· μετά δεν αλλάζει.
 */
@Document(collection = PaymentAuditEntry.COLLECTION)
public class PaymentAuditEntry {

    public static final String COLLECTION = "payment_audit";

    /** Ένα HTTP αίτημα (μέθοδος, URL, headers, body). */
    public record Request(String method, String url, Map<String, String> headers, Object body) { }

    /** Η απάντηση σε αυτό. */
    public record Response(Integer status, Map<String, String> headers, Object body) { }

    /** Σφάλμα (π.χ. timeout): τύπος και μήνυμα. */
    public record Error(String type, String message) { }

    @Id
    private String id;
    private Instant at;
    private AuditDirection direction;
    private AuditKind kind;
    private String paymentId;
    private Long orderCode;
    private String transactionId;
    private String userId;
    private String userEmail;
    private Request request;
    private Response response;
    private Long durationMs;
    private Error error;
    /** Τι αποφασίστηκε, π.χ. PAID, IGNORED, ALREADY_PAID. */
    private String outcome;
    /** Λεπτομέρειες των εσωτερικών γεγονότων (ποσό, περίοδος, πόντοι κ.λπ.). */
    private Map<String, Object> details;
    private String clientIp;
    private String correlationId;
    private String vivaEnvironment;

    protected PaymentAuditEntry() { }

    PaymentAuditEntry(AuditDirection direction, AuditKind kind) {
        this.at = Instant.now();
        this.direction = direction;
        this.kind = kind;
    }

    // Αλυσιδωτοί setters: audit.start(...).paymentId(...).outcome(...)

    public PaymentAuditEntry paymentId(String v) { this.paymentId = v; return this; }
    public PaymentAuditEntry orderCode(Long v) { this.orderCode = v; return this; }
    public PaymentAuditEntry transactionId(String v) { this.transactionId = v; return this; }
    public PaymentAuditEntry userId(String v) { this.userId = v; return this; }
    public PaymentAuditEntry userEmail(String v) { this.userEmail = v; return this; }
    public PaymentAuditEntry request(Request v) { this.request = v; return this; }
    public PaymentAuditEntry response(Response v) { this.response = v; return this; }
    public PaymentAuditEntry durationMs(Long v) { this.durationMs = v; return this; }
    public PaymentAuditEntry error(Throwable t) {
        this.error = t == null ? null : new Error(t.getClass().getSimpleName(), t.getMessage());
        return this;
    }
    public PaymentAuditEntry outcome(String v) { this.outcome = v; return this; }
    public PaymentAuditEntry detail(String key, Object value) {
        if (details == null) details = new LinkedHashMap<>();
        details.put(key, value);
        return this;
    }
    PaymentAuditEntry clientIp(String v) { this.clientIp = v; return this; }
    PaymentAuditEntry correlationId(String v) { this.correlationId = v; return this; }
    PaymentAuditEntry vivaEnvironment(String v) { this.vivaEnvironment = v; return this; }
    void details(Map<String, Object> v) { this.details = v; }
    void error(Error v) { this.error = v; }

    public String getId() { return id; }
    public Instant getAt() { return at; }
    public AuditDirection getDirection() { return direction; }
    public AuditKind getKind() { return kind; }
    public String getPaymentId() { return paymentId; }
    public Long getOrderCode() { return orderCode; }
    public String getTransactionId() { return transactionId; }
    public String getUserId() { return userId; }
    public String getUserEmail() { return userEmail; }
    public Request getRequest() { return request; }
    public Response getResponse() { return response; }
    public Long getDurationMs() { return durationMs; }
    public Error getError() { return error; }
    public String getOutcome() { return outcome; }
    public Map<String, Object> getDetails() { return details; }
    public String getClientIp() { return clientIp; }
    public String getCorrelationId() { return correlationId; }
    public String getVivaEnvironment() { return vivaEnvironment; }
}
