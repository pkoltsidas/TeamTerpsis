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
 * Όριο αποτυχημένων συνδέσεων (βλ. OWASP Authentication Cheat Sheet), σε δύο επίπεδα:
 * <ul>
 *   <li><b>email + IP</b>: μετά από {@code maxAttempts} αποτυχίες κλειδώνει για {@code lockDuration}.
 *       Μετράει ανά IP ώστε κάποιος τρίτος να μη μπορεί να κλειδώνει επίτηδες τον λογαριασμό
 *       ενός άλλου χρήστη από τη δική του σύνδεση.</li>
 *   <li><b>IP</b>: μετά από {@code ipMaxAttempts} αποτυχίες (σε οποιαδήποτε email) κλειδώνει όλη η IP,
 *       για να σταματάει όποιον δοκιμάζει πολλούς λογαριασμούς (credential stuffing / password spraying).</li>
 * </ul>
 * Οι αποτυχίες «ξεχνιούνται» αν περάσει {@code window} χωρίς κλείδωμα.
 * <p>
 * Κάθε προσπάθεια <b>δεσμεύεται ατομικά πριν</b> ελεγχθεί ο κωδικός ({@link #tryAcquire}), ώστε πολλά
 * παράλληλα requests να μην μπορούν να ξεπεράσουν το όριο. Αν ο κωδικός είναι σωστός η δέσμευση επιστρέφεται
 * ({@link #onSuccess}).
 * <p>
 * Κρατιέται στη μνήμη: αρκεί για έναν server, μηδενίζεται σε restart.
 */
@Service
public class LoginAttemptService {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);

    /** Αποτέλεσμα του {@link #tryAcquire}: ή επιτρέπεται η προσπάθεια ή είναι κλειδωμένο για τόσα δευτερόλεπτα. */
    public record Permit(boolean allowed, long retryAfterSeconds) {
        static Permit ok() { return new Permit(true, 0); }
        static Permit locked(long seconds) { return new Permit(false, seconds); }
    }

    /** failures: αποτυχίες (μαζί με όσες εκκρεμούν) από το windowStart· lockedUntil: null αν δεν είναι κλειδωμένο. */
    private record Counter(int failures, Instant windowStart, Instant lockedUntil) { }

    private final ConcurrentHashMap<String, Counter> accounts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Counter> ips = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final int ipMaxAttempts;
    private final Duration lockDuration;
    private final Duration window;
    private final Clock clock;

    @Autowired
    public LoginAttemptService(@Value("${app.login.max-attempts:5}") int maxAttempts,
                               @Value("${app.login.ip-max-attempts:20}") int ipMaxAttempts,
                               @Value("${app.login.lock-minutes:5}") long lockMinutes,
                               @Value("${app.login.window-minutes:15}") long windowMinutes) {
        this(maxAttempts, ipMaxAttempts, Duration.ofMinutes(lockMinutes), Duration.ofMinutes(windowMinutes),
                Clock.systemUTC());
    }

    LoginAttemptService(int maxAttempts, int ipMaxAttempts, Duration lockDuration, Duration window, Clock clock) {
        if (maxAttempts < 1 || ipMaxAttempts < 1) throw new IllegalArgumentException("max attempts must be >= 1");
        this.maxAttempts = maxAttempts;
        this.ipMaxAttempts = ipMaxAttempts;
        this.lockDuration = lockDuration;
        this.window = window;
        this.clock = clock;
    }

    /**
     * Δεσμεύει μία προσπάθεια για email και IP. Αν κάποιο από τα δύο είναι κλειδωμένο δεν δεσμεύεται τίποτα.
     * Μετά τον έλεγχο του κωδικού πρέπει να κληθεί {@link #onSuccess} ή {@link #onFailure}.
     */
    public synchronized Permit tryAcquire(String email, String ip) {
        Instant now = clock.instant();
        long locked = Math.max(secondsLeft(accounts, accountKey(email, ip), now), secondsLeft(ips, ip, now));
        if (locked > 0) return Permit.locked(locked);
        // Όσες προσπάθειες εκκρεμούν ήδη φτάνουν το όριο: η επόμενη δεν ξεκινάει καν
        if (atLimit(accounts.get(accountKey(email, ip)), maxAttempts)
                || atLimit(ips.get(ip), ipMaxAttempts)) {
            return Permit.locked(lockDuration.toSeconds());
        }
        increment(accounts, accountKey(email, ip), now);
        increment(ips, ip, now);
        return Permit.ok();
    }

    /** Λάθος κωδικός: αν φτάσαμε το όριο κλειδώνει. Επιστρέφει τις προσπάθειες που απομένουν (0 = κλείδωσε). */
    public synchronized int onFailure(String email, String ip) {
        Instant now = clock.instant();
        Counter account = lockIfOver(accounts, accountKey(email, ip), maxAttempts, now);
        Counter byIp = lockIfOver(ips, ip, ipMaxAttempts, now);
        if (account != null && account.lockedUntil() != null) {
            log.warn("Login locked for {} from {} after {} failed attempts", email, ip, account.failures());
        }
        if (byIp != null && byIp.lockedUntil() != null) {
            log.warn("Login locked for all accounts from {} after {} failed attempts", ip, byIp.failures());
        }
        int accountLeft = account == null ? maxAttempts : Math.max(0, maxAttempts - account.failures());
        int ipLeft = byIp == null ? ipMaxAttempts : Math.max(0, ipMaxAttempts - byIp.failures());
        return Math.min(accountLeft, ipLeft);
    }

    /**
     * Σωστός κωδικός: μηδενίζει τον μετρητή του email σε αυτή την IP. Στον μετρητή της IP επιστρέφει μόνο
     * τη δέσμευση αυτής της προσπάθειας, ώστε ένας έγκυρος λογαριασμός να μη «ξεπλένει» αποτυχίες σε άλλους.
     */
    public synchronized void onSuccess(String email, String ip) {
        accounts.remove(accountKey(email, ip));
        ips.computeIfPresent(ip, (k, c) -> c.failures() <= 1 && c.lockedUntil() == null
                ? null : new Counter(Math.max(0, c.failures() - 1), c.windowStart(), c.lockedUntil()));
    }

    /** Δευτερόλεπτα κλειδώματος για email+IP (0 αν δεν είναι κλειδωμένο). */
    public synchronized long secondsLocked(String email, String ip) {
        Instant now = clock.instant();
        return Math.max(secondsLeft(accounts, accountKey(email, ip), now), secondsLeft(ips, ip, now));
    }

    /** Καθαρίζει ληγμένες εγγραφές, ώστε η μνήμη να μη μεγαλώνει απεριόριστα. */
    @Scheduled(fixedDelayString = "PT1M")
    public synchronized void purgeExpired() {
        Instant now = clock.instant();
        accounts.values().removeIf(c -> expired(c, now));
        ips.values().removeIf(c -> expired(c, now));
    }

    // ---------------------------------------------------------------------------------------------

    private static String accountKey(String email, String ip) {
        return email + '|' + ip;
    }

    private boolean expired(Counter c, Instant now) {
        return c.lockedUntil() != null
                ? !now.isBefore(c.lockedUntil())
                : !now.isBefore(c.windowStart().plus(window));
    }

    /** Δευτερόλεπτα (στρογγυλεμένα προς τα πάνω) μέχρι να ξεκλειδώσει· σβήνει την εγγραφή αν έχει λήξει. */
    private long secondsLeft(ConcurrentHashMap<String, Counter> map, String key, Instant now) {
        Counter c = map.get(key);
        if (c == null) return 0;
        if (expired(c, now)) {
            map.remove(key);
            return 0;
        }
        if (c.lockedUntil() == null) return 0;
        return Math.max(1, (Duration.between(now, c.lockedUntil()).toMillis() + 999) / 1000);
    }

    private static boolean atLimit(Counter c, int max) {
        return c != null && c.failures() >= max;
    }

    private void increment(ConcurrentHashMap<String, Counter> map, String key, Instant now) {
        map.compute(key, (k, c) -> c == null || expired(c, now)
                ? new Counter(1, now, null)
                : new Counter(c.failures() + 1, c.windowStart(), c.lockedUntil()));
    }

    private Counter lockIfOver(ConcurrentHashMap<String, Counter> map, String key, int max, Instant now) {
        return map.computeIfPresent(key, (k, c) -> c.lockedUntil() == null && c.failures() >= max
                ? new Counter(c.failures(), c.windowStart(), now.plus(lockDuration))
                : c);
    }
}
