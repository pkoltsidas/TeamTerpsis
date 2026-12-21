package gr.team.app.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Όριο κλήσεων ανά IP για το webhook της Viva. Το webhook είναι ανοιχτό και κάθε κλήση ρωτάει τη Viva,
 * οπότε χωρίς όριο οποιοσδήποτε θα μπορούσε να μας κάνει να τη βομβαρδίζουμε (και να μας κόψει).
 * <p>
 * Απλό παράθυρο ενός λεπτού ανά IP: μέχρι {@code maxPerMinute} κλήσεις, μετά «όχι» μέχρι να ξεκινήσει
 * νέο παράθυρο. Η IP είναι η πραγματική του χρήστη (X-Forwarded-For από τον Caddy, βλ. FORWARD_HEADERS_STRATEGY).
 * <p>
 * Κρατιέται στη μνήμη: αρκεί για έναν server, μηδενίζεται σε restart.
 */
@Service
public class WebhookRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(WebhookRateLimiter.class);

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private record Counter(int calls, Instant windowStart) { }

    private final ConcurrentHashMap<String, Counter> ips = new ConcurrentHashMap<>();
    private final int maxPerMinute;
    private final Clock clock;

    @Autowired
    public WebhookRateLimiter(@Value("${app.viva.webhook-max-per-minute:60}") int maxPerMinute) {
        this(maxPerMinute, Clock.systemUTC());
    }

    WebhookRateLimiter(int maxPerMinute, Clock clock) {
        if (maxPerMinute < 1) throw new IllegalArgumentException("max per minute must be >= 1");
        this.maxPerMinute = maxPerMinute;
        this.clock = clock;
    }

    /** Μετράει την κλήση· false αν η IP έχει ξεπεράσει το όριο σε αυτό το λεπτό. */
    public boolean tryAcquire(String ip) {
        Instant now = clock.instant();
        Counter c = ips.compute(ip, (k, old) -> old == null || expired(old, now)
                ? new Counter(1, now)
                : new Counter(old.calls() + 1, old.windowStart()));
        // Μία γραμμή στο log μόλις ξεπεραστεί το όριο, όχι σε κάθε κλήση
        if (c.calls() == maxPerMinute + 1) log.warn("Webhook Viva: πάνω από {} κλήσεις/λεπτό από {}", maxPerMinute, ip);
        return c.calls() <= maxPerMinute;
    }

    /** Καθαρίζει ληγμένες εγγραφές, ώστε η μνήμη να μη μεγαλώνει απεριόριστα. */
    @Scheduled(fixedDelayString = "PT1M")
    public void purgeExpired() {
        Instant now = clock.instant();
        ips.values().removeIf(c -> expired(c, now));
    }

    private static boolean expired(Counter c, Instant now) {
        return !now.isBefore(c.windowStart().plus(WINDOW));
    }
}
