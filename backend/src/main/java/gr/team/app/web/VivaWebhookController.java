package gr.team.app.web;

import com.fasterxml.jackson.databind.JsonNode;
import gr.team.app.exception.NotFoundException;
import gr.team.app.payment.VivaClient;
import gr.team.app.service.SubscriptionService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Webhook της Viva (ανοιχτό, χωρίς σύνδεση): ολοκληρώνει την πληρωμή ακόμα κι αν ο χρήστης έκλεισε
 * τον browser πριν γυρίσει στο app. Το περιεχόμενο δεν είναι υπογεγραμμένο, γι' αυτό κρατάμε μόνο το
 * transaction id και ρωτάμε την ίδια τη Viva για το αποτέλεσμα.
 */
@RestController
@RequestMapping("/api/payments/viva/webhook")
public class VivaWebhookController {

    /** «Transaction Payment Created». */
    static final int PAYMENT_CREATED = 1796;

    private final VivaClient viva;
    private final SubscriptionService subscriptions;

    public VivaWebhookController(VivaClient viva, SubscriptionService subscriptions) {
        this.viva = viva;
        this.subscriptions = subscriptions;
    }

    /** Επιβεβαίωση του URL όταν το δηλώνεις στη Viva: επιστρέφουμε το κλειδί του λογαριασμού. */
    @GetMapping
    public Map<String, String> verify() {
        return Map.of("Key", viva.webhookKey().orElseThrow(() -> new NotFoundException("Το webhook δεν είναι ενεργό")));
    }

    /** Σφάλμα (5xx) μόνο αν δεν απάντησε η Viva: τότε το webhook ξαναστέλνεται αργότερα. */
    @PostMapping
    public void event(@RequestBody JsonNode body) {
        if (!viva.isConfigured() || body.path("EventTypeId").asInt() != PAYMENT_CREATED) return;
        String transactionId = body.path("EventData").path("TransactionId").asText("");
        if (!transactionId.isEmpty()) subscriptions.completeFromWebhook(transactionId);
    }
}
