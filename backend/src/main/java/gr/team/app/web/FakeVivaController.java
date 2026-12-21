package gr.team.app.web;

import gr.team.app.exception.NotFoundException;
import gr.team.app.payment.VivaClient;
import gr.team.app.service.SubscriptionService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.Locale;

/**
 * Ψεύτικη σελίδα πληρωμής της Viva, για τοπικές δοκιμές χωρίς λογαριασμό στη Viva (VIVA_ENV=fake).
 * Σε κάθε άλλο περιβάλλον απαντάει 404.
 * <p>
 * Τα κουμπιά κάνουν ό,τι θα έκανε η Viva: γυρίζουν τον χρήστη στο Success URL με {@code ?t=<transactionId>}
 * (ή στο Failure URL), ή στέλνουν μόνο το «webhook», σαν να έκλεισε ο χρήστης τον browser.
 * Από εκεί και πέρα περνάει από την κανονική ροή του app (confirm → complete).
 */
@RestController
@RequestMapping("/api/payments/fake")
public class FakeVivaController {

    private final VivaClient viva;
    private final SubscriptionService subscriptions;

    public FakeVivaController(VivaClient viva, SubscriptionService subscriptions) {
        this.viva = viva;
        this.subscriptions = subscriptions;
    }

    @GetMapping(value = "/checkout", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
    public String checkout(@RequestParam long ref) {
        int cents = amount(ref);
        String euros = String.format(Locale.GERMANY, "%.2f €", cents / 100.0);
        return """
                <!DOCTYPE html>
                <html lang="el"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
                <title>Ψεύτικη Viva</title>
                <style>
                  body { font-family: system-ui, sans-serif; max-width: 460px; margin: 40px auto; padding: 0 16px; }
                  .warn { background: #fff3cd; border: 1px solid #e0c36a; padding: 10px 12px; border-radius: 8px; }
                  form { margin: 10px 0; } button { width: 100%%; padding: 12px; font-size: 16px; border-radius: 8px; cursor: pointer; }
                  .ok { background: #1a7f37; color: #fff; border: 0; } small { color: #666; }
                </style></head>
                <body>
                  <p class="warn"><strong>Ψεύτικη Viva (VIVA_ENV=fake)</strong>: μόνο για τοπικές δοκιμές, καμία πραγματική χρέωση.</p>
                  <h1>Πληρωμή %s</h1>
                  <p><small>Παραγγελία %d</small></p>
                  <form method="post" action="/api/payments/fake/pay?ref=%d"><button class="ok">Επιτυχής πληρωμή</button></form>
                  <form method="post" action="/api/payments/fake/cancel"><button>Ακύρωση / αποτυχία</button></form>
                  <form method="post" action="/api/payments/fake/pay?ref=%d&amp;wrongAmount=true"><button>Πληρωμή με λάθος ποσό</button></form>
                  <form method="post" action="/api/payments/fake/pay?ref=%d&amp;webhookOnly=true"><button>Πληρωμή μόνο με webhook</button></form>
                  <p><small>«Μόνο με webhook»: σαν να έκλεισε ο χρήστης τον browser μετά την πληρωμή· η συνδρομή
                  ενημερώνεται από το webhook και μετά γυρνάς στο app.</small></p>
                </body></html>
                """.formatted(euros, ref, ref, ref, ref);
    }

    @PostMapping("/pay")
    public ResponseEntity<Void> pay(@RequestParam long ref,
                                    @RequestParam(defaultValue = "false") boolean wrongAmount,
                                    @RequestParam(defaultValue = "false") boolean webhookOnly) {
        int cents = amount(ref);
        String transactionId = viva.fakePay(ref, wrongAmount ? cents + 1 : cents);
        if (webhookOnly) {
            subscriptions.completeFromWebhook(transactionId);
            return redirect("/account?tab=subscription");
        }
        return redirect("/payment/success?t=" + transactionId + "&s=" + ref);
    }

    @PostMapping("/cancel")
    public ResponseEntity<Void> cancel() {
        requireFake();
        return redirect("/payment/failure");
    }

    private int amount(long ref) {
        requireFake();
        return viva.fakeOrderAmount(ref).orElseThrow(() -> new NotFoundException("Η παραγγελία δεν βρέθηκε"));
    }

    private void requireFake() {
        if (!viva.isFake()) throw new NotFoundException("Δεν βρέθηκε");
    }

    /** Σχετικό redirect: μένουμε στο localhost:4200 (το ng serve προωθεί μόνο το /api στο backend). */
    private static ResponseEntity<Void> redirect(String path) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).header(HttpHeaders.LOCATION, URI.create(path).toString()).build();
    }
}
