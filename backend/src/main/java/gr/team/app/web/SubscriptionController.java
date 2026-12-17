package gr.team.app.web;

import gr.team.app.dto.SubscriptionDtos.CheckoutResponse;
import gr.team.app.dto.SubscriptionDtos.ConfirmRequest;
import gr.team.app.dto.SubscriptionDtos.MySubscription;
import gr.team.app.service.SubscriptionService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Η συνδρομή μου: κατάσταση, ιστορικό, πληρωμή με κάρτα (Viva). */
@RestController
@RequestMapping("/api/me/subscription")
public class SubscriptionController {

    private final SubscriptionService subscriptions;

    public SubscriptionController(SubscriptionService subscriptions) {
        this.subscriptions = subscriptions;
    }

    @GetMapping
    public MySubscription mine(Authentication auth) {
        return subscriptions.mine(auth.getName());
    }

    /** Ξεκινά πληρωμή ενός μήνα· το frontend πηγαίνει τον χρήστη στο checkoutUrl της Viva. */
    @PostMapping("/checkout")
    public CheckoutResponse checkout(Authentication auth) {
        return subscriptions.checkout(auth.getName());
    }

    /** Μετά την επιστροφή από τη Viva (Success URL με ?t=…). */
    @PostMapping("/confirm")
    public MySubscription confirm(Authentication auth, @Valid @RequestBody ConfirmRequest req) {
        return subscriptions.confirm(auth.getName(), req.transactionId());
    }
}
