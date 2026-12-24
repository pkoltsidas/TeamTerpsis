package gr.team.app.web.admin;

import gr.team.app.audit.PaymentAuditEntry;
import gr.team.app.dto.SubscriptionDtos.AdminOverview;
import gr.team.app.dto.SubscriptionDtos.ManualPaymentRequest;
import gr.team.app.dto.SubscriptionDtos.SettingsRequest;
import gr.team.app.service.SubscriptionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Ο admin βλέπει ποιος έχει πληρώσει, αλλάζει το μηνιαίο ποσό, καταχωρεί πληρωμές με μετρητά και ακυρώνει πληρωμές. */
@RestController
@RequestMapping("/api/admin/subscriptions")
public class AdminSubscriptionController {

    private final SubscriptionService subscriptions;

    public AdminSubscriptionController(SubscriptionService subscriptions) {
        this.subscriptions = subscriptions;
    }

    @GetMapping
    public AdminOverview overview() {
        return subscriptions.overview();
    }

    @PutMapping("/settings")
    public AdminOverview settings(@Valid @RequestBody SettingsRequest req) {
        return subscriptions.updateAmount(req.monthlyAmountCents());
    }

    @PostMapping("/{userId}/manual")
    public AdminOverview manual(@PathVariable String userId, @Valid @RequestBody ManualPaymentRequest req) {
        return subscriptions.addManual(userId, req.months(), req.note(), req.memberCode());
    }

    /** Το ιστορικό (audit) μιας πληρωμής: κλήσεις στη Viva, webhooks, αποφάσεις, με χρονική σειρά. */
    @GetMapping("/payments/{paymentId}/audit")
    public List<PaymentAuditEntry> audit(@PathVariable String paymentId) {
        return subscriptions.audit(paymentId);
    }

    /** Ακύρωση πληρωμής για επιστροφή χρημάτων (τα χρήματα επιστρέφονται χωριστά, από τη Viva). */
    @PostMapping("/payments/{paymentId}/refund")
    public AdminOverview refund(@PathVariable String paymentId) {
        return subscriptions.refund(paymentId);
    }
}
