package gr.team.app.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import gr.team.app.enums.AuditDirection;
import gr.team.app.enums.AuditKind;
import gr.team.app.audit.PaymentAudit;
import gr.team.app.audit.PaymentAuditEntry;
import gr.team.app.exception.NotFoundException;
import gr.team.app.payment.VivaClient;
import gr.team.app.security.WebhookRateLimiter;
import gr.team.app.service.SubscriptionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Webhook της Viva (ανοιχτό, χωρίς σύνδεση): ολοκληρώνει την πληρωμή ακόμα κι αν ο χρήστης έκλεισε
 * τον browser πριν γυρίσει στο app. Το περιεχόμενο δεν είναι υπογεγραμμένο, γι' αυτό κρατάμε μόνο το
 * transaction id και ρωτάμε την ίδια τη Viva για το αποτέλεσμα.
 * <p>
 * Audit: το body καταγράφεται ακατέργαστο, όπως ήρθε, μαζί με την IP και τι αποφασίστηκε.
 * Οι κλήσεις πάνω από το όριο (429) δεν καταγράφονται, για να μη γεμίσει η ουρά του audit από επίθεση.
 */
@RestController
@RequestMapping("/api/payments/viva/webhook")
public class VivaWebhookController {

    /** «Transaction Payment Created». */
    static final int PAYMENT_CREATED = 1796;
    private static final String PATH = "/api/payments/viva/webhook";

    private final VivaClient viva;
    private final SubscriptionService subscriptions;
    private final WebhookRateLimiter limiter;
    private final PaymentAudit audit;
    private final ObjectMapper json;

    public VivaWebhookController(VivaClient viva, SubscriptionService subscriptions, WebhookRateLimiter limiter,
                                 PaymentAudit audit, ObjectMapper json) {
        this.viva = viva;
        this.subscriptions = subscriptions;
        this.limiter = limiter;
        this.audit = audit;
        this.json = json;
    }

    /** Επιβεβαίωση του URL όταν το δηλώνεις στη Viva: επιστρέφουμε το κλειδί του λογαριασμού. */
    @GetMapping
    public Map<String, String> verify(HttpServletRequest request) {
        PaymentAuditEntry entry = audit.start(AuditDirection.INBOUND, AuditKind.WEBHOOK_VERIFY)
                .request(new PaymentAuditEntry.Request("GET", PATH, PaymentAudit.headers(request), null));
        audit.save(entry);
        String key = viva.webhookKey().orElse(null);
        if (key == null) {
            entry.outcome("NOT_CONFIGURED").response(new PaymentAuditEntry.Response(404, null, null));
            throw new NotFoundException("Το webhook δεν είναι ενεργό");
        }
        Map<String, String> body = Map.of("Key", key);
        // Το κλειδί το κρύβει ο AuditRedactor πριν αποθηκευτεί
        entry.outcome("OK").response(new PaymentAuditEntry.Response(200, null, body));
        return body;
    }

    /**
     * Σφάλμα (5xx) μόνο αν δεν απάντησε η Viva: τότε το webhook ξαναστέλνεται αργότερα.
     * Πάνω από το όριο κλήσεων της IP: 429, χωρίς να ρωτήσουμε τη Viva.
     */
    @PostMapping
    public ResponseEntity<Void> event(@RequestBody(required = false) String raw, HttpServletRequest request) {
        if (!limiter.tryAcquire(request.getRemoteAddr())) return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();

        PaymentAuditEntry entry = audit.start(AuditDirection.INBOUND, AuditKind.WEBHOOK_EVENT)
                .request(new PaymentAuditEntry.Request("POST", PATH, PaymentAudit.headers(request),
                        audit.body(raw, request.getHeader(HttpHeaders.CONTENT_TYPE))));
        audit.save(entry);
        try {
            JsonNode body;
            try {
                body = json.readTree(raw == null ? "" : raw);
            } catch (Exception invalid) {
                return respond(entry, "INVALID_JSON", HttpStatus.BAD_REQUEST);
            }
            if (body == null || !viva.isConfigured() || body.path("EventTypeId").asInt() != PAYMENT_CREATED) {
                return respond(entry, "IGNORED", HttpStatus.OK);
            }
            String transactionId = body.path("EventData").path("TransactionId").asText("");
            if (transactionId.isEmpty()) return respond(entry, "IGNORED", HttpStatus.OK);
            entry.transactionId(transactionId);
            return respond(entry, subscriptions.completeFromWebhook(transactionId).name(), HttpStatus.OK);
        } catch (RuntimeException e) {
            entry.outcome(SubscriptionService.Outcome.ERROR.name()).error(e);
            throw e;
        }
    }

    private static ResponseEntity<Void> respond(PaymentAuditEntry entry, String outcome, HttpStatus status) {
        entry.outcome(outcome).response(new PaymentAuditEntry.Response(status.value(), null, null));
        return ResponseEntity.status(status).build();
    }
}
