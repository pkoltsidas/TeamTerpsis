package gr.team.app.audit;

import gr.team.app.enums.AuditDirection;
import gr.team.app.enums.AuditKind;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Καταγραφή (audit) πληρωμών: κάθε κλήση στη Viva, κάθε webhook, κάθε απόφαση του app.
 * <p>
 * <b>Ποτέ δεν χαλάει ούτε καθυστερεί μια πληρωμή:</b>
 * <ul>
 *   <li>Μέσα σε αίτημα HTTP οι εγγραφές κρατιούνται στη μνήμη και φεύγουν όταν τελειώσει το αίτημα
 *       ({@link PaymentAuditFilter}), δηλαδή μετά το commit (ή το rollback: καταγράφονται και οι αποτυχίες).</li>
 *   <li>Η εγγραφή στη Mongo γίνεται σε δικό της νήμα, με ουρά {@value #QUEUE} θέσεων.</li>
 *   <li>Αν η Mongo δεν απαντά ή η ουρά γέμισε, η εγγραφή (ήδη χωρίς μυστικά) γράφεται ολόκληρη ως JSON στο
 *       logs/payments.log με σήμανση AUDIT_FALLBACK. Καμία εξαίρεση δεν φτάνει στον καλούντα.</li>
 * </ul>
 * Κάθε εγγραφή δίνει και μία γραμμή στον logger «payments» (logs/payments.log), χωρίς body.
 */
@Service
public class PaymentAudit {

    /** Ο logger του αρχείου logs/payments.log (βλ. logback-spring.xml). */
    public static final Logger PAYMENTS = LoggerFactory.getLogger("payments");
    private static final Logger log = LoggerFactory.getLogger(PaymentAudit.class);

    static final int QUEUE = 1000;
    /** Μεγαλύτερα body κόβονται (η Viva στέλνει λίγα KB· ό,τι παραπάνω είναι ύποπτο). */
    static final int MAX_BODY_CHARS = 64 * 1024;
    /** Πόσες εγγραφές μιας πληρωμής βλέπει ο admin. */
    static final int MAX_HISTORY = 500;

    private final AuditWriter writer;
    private final ObjectMapper json;
    private final String vivaEnvironment;
    private final int retentionDays;
    private final ThreadPoolExecutor executor;
    /** Οι εγγραφές του τρέχοντος αιτήματος, μέχρι να τελειώσει (null = εκτός αιτήματος). */
    private final ThreadLocal<List<PaymentAuditEntry>> pending = new ThreadLocal<>();

    public PaymentAudit(AuditWriter writer, ObjectMapper json,
                        @Value("${app.viva.environment:demo}") String vivaEnvironment,
                        @Value("${app.audit.retention-days:1825}") int retentionDays) {
        this.writer = writer;
        this.json = json;
        this.vivaEnvironment = vivaEnvironment.trim().toLowerCase(Locale.ROOT);
        this.retentionDays = retentionDays;
        // Ένα νήμα: οι εγγραφές φτάνουν στη Mongo με τη σειρά που έγιναν
        this.executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(QUEUE), r -> {
            Thread t = new Thread(r, "payment-audit");
            t.setDaemon(true);
            return t;
        }, new ThreadPoolExecutor.AbortPolicy());
    }

    // ---------- Καταγραφή ----------

    /** Νέα εγγραφή με ό,τι ξέρουμε ήδη (correlationId, πληρωμή και χρήστης από το MDC, IP). Αποθηκεύεται με {@link #save}. */
    public PaymentAuditEntry start(AuditDirection direction, AuditKind kind) {
        PaymentAuditEntry e = new PaymentAuditEntry(direction, kind)
                .correlationId(MDC.get(PaymentMdc.CORRELATION_ID))
                .vivaEnvironment(vivaEnvironment)
                .clientIp(clientIp());
        fillFromMdc(e);
        return e;
    }

    /**
     * Μέσα σε αίτημα: μπαίνει στη σειρά και φεύγει στο τέλος του (μπορεί να συμπληρωθεί μέχρι τότε, π.χ. outcome).
     * Εκτός αιτήματος: φεύγει αμέσως, οπότε πρέπει να είναι ήδη πλήρης.
     */
    public void save(PaymentAuditEntry e) {
        try {
            List<PaymentAuditEntry> buffer = pending.get();
            if (buffer != null) buffer.add(e);
            else submit(e);
        } catch (RuntimeException x) {
            log.warn("Audit πληρωμών: δεν καταγράφηκε {}: {}", e.getKind(), x.toString());
        }
    }

    /** Αρχή αιτήματος (από το {@link PaymentAuditFilter}). */
    void begin() {
        pending.set(new ArrayList<>());
    }

    /**
     * Τέλος αιτήματος: ό,τι έμαθε το αίτημα (π.χ. το paymentId, που στην επιστροφή του χρήστη βρίσκεται μετά
     * την ερώτηση στη Viva) συμπληρώνεται σε όλες τις εγγραφές του, και φεύγουν με τη σειρά.
     */
    void flush() {
        List<PaymentAuditEntry> buffer = pending.get();
        pending.remove();
        if (buffer == null || buffer.isEmpty()) return;
        for (PaymentAuditEntry e : buffer) {
            try {
                fillFromMdc(e);
                submit(e);
            } catch (RuntimeException x) {
                log.warn("Audit πληρωμών: δεν καταγράφηκε {}: {}", e.getKind(), x.toString());
            }
        }
    }

    /** Οι εγγραφές μιας πληρωμής με χρονική σειρά. Πετάει DataAccessException αν η Mongo δεν απαντά. */
    public List<PaymentAuditEntry> history(String paymentId) {
        return writer.findByPaymentId(paymentId, MAX_HISTORY);
    }

    // ---------- Body και headers ----------

    /** Body ως έγγραφο αν είναι JSON (ή φόρμα), αλλιώς ως κείμενο· null αν είναι άδειο. */
    public Object body(byte[] bytes, String contentType) {
        if (bytes == null || bytes.length == 0) return null;
        return body(new String(bytes, StandardCharsets.UTF_8), contentType);
    }

    public Object body(String text, String contentType) {
        if (text == null || text.isBlank()) return null;
        if (text.length() > MAX_BODY_CHARS) {
            return text.substring(0, MAX_BODY_CHARS) + "…(κόπηκε: " + text.length() + " χαρακτήρες)";
        }
        String type = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        if (type.contains("application/x-www-form-urlencoded")) return form(text);
        String trimmed = text.trim();
        if (type.contains("json") || trimmed.startsWith("{") || trimmed.startsWith("[")) {
            try {
                return json.readValue(trimmed, Object.class);
            } catch (Exception notJson) {
                return text;
            }
        }
        return text;
    }

    public static Map<String, String> headers(HttpHeaders headers) {
        Map<String, String> out = new LinkedHashMap<>();
        if (headers != null) headers.forEach((name, values) -> out.put(name, String.join(", ", values)));
        return out;
    }

    public static Map<String, String> headers(HttpServletRequest request) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String name : Collections.list(request.getHeaderNames())) {
            out.put(name, String.join(", ", Collections.list(request.getHeaders(name))));
        }
        return out;
    }

    private static Map<String, String> form(String text) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String pair : text.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            String k = URLDecoder.decode(eq < 0 ? pair : pair.substring(0, eq), StandardCharsets.UTF_8);
            String v = eq < 0 ? "" : URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            out.put(k, v);
        }
        return out;
    }

    // ---------- Εγγραφή στη Mongo / στο αρχείο ----------

    /** Μυστικά έξω, γραμμή στο payments.log, και στη σειρά για τη Mongo (ή AUDIT_FALLBACK). */
    private void submit(PaymentAuditEntry e) {
        AuditRedactor.redact(e);
        logLine(e);
        try {
            executor.execute(() -> store(e));
        } catch (RejectedExecutionException full) {
            fallback(e, "η ουρά του audit είναι γεμάτη");
        }
    }

    private void store(PaymentAuditEntry e) {
        try {
            writer.write(e);
        } catch (Throwable x) {
            fallback(e, x.getClass().getSimpleName() + ": " + x.getMessage());
        }
    }

    /** Η Mongo δεν πήρε την εγγραφή: γράφεται ολόκληρη (ήδη χωρίς μυστικά) στο payments.log. */
    private void fallback(PaymentAuditEntry e, String reason) {
        try {
            withEntryMdc(e, () -> {
                String entry;
                try {
                    entry = json.writeValueAsString(e);
                } catch (Exception x) {
                    entry = "{\"kind\":\"" + e.getKind() + "\",\"paymentId\":\"" + e.getPaymentId() + "\"}";
                }
                PAYMENTS.warn("AUDIT_FALLBACK {} reason={}", entry, AuditRedactor.text(reason));
            });
        } catch (Throwable ignored) {
            // Ούτε το αρχείο δεν δουλεύει: δεν μπορούμε να κάνουμε τίποτα άλλο, η πληρωμή συνεχίζει.
        }
    }

    /** Μία γραμμή ανά γεγονός στο payments.log: τι έγινε, όχι τα body. */
    private void logLine(PaymentAuditEntry e) {
        withEntryMdc(e, () -> PAYMENTS.info("{} {} status={} outcome={} durationMs={}{}",
                e.getKind(), e.getDirection(),
                e.getResponse() == null ? null : e.getResponse().status(),
                e.getOutcome(), e.getDurationMs(),
                e.getError() == null ? "" : " error=" + e.getError().type() + ": " + e.getError().message()));
    }

    /** Η γραμμή του log παίρνει τα στοιχεία της εγγραφής (όχι ό,τι έχει τυχόν το MDC του νήματος). */
    private static void withEntryMdc(PaymentAuditEntry e, Runnable action) {
        Map<String, String> previous = MDC.getCopyOfContextMap();
        try {
            putOrRemove(PaymentMdc.CORRELATION_ID, e.getCorrelationId());
            putOrRemove(PaymentMdc.PAYMENT_ID, e.getPaymentId());
            putOrRemove(PaymentMdc.ORDER_CODE, e.getOrderCode() == null ? null : String.valueOf(e.getOrderCode()));
            putOrRemove(PaymentMdc.TRANSACTION_ID, e.getTransactionId());
            putOrRemove(PaymentMdc.USER_ID, e.getUserId());
            action.run();
        } finally {
            if (previous == null) MDC.clear();
            else MDC.setContextMap(previous);
        }
    }

    private static void putOrRemove(String key, String value) {
        if (value == null) MDC.remove(key);
        else MDC.put(key, value);
    }

    private static void fillFromMdc(PaymentAuditEntry e) {
        if (e.getPaymentId() == null) e.paymentId(MDC.get(PaymentMdc.PAYMENT_ID));
        if (e.getOrderCode() == null && MDC.get(PaymentMdc.ORDER_CODE) != null) {
            e.orderCode(Long.valueOf(MDC.get(PaymentMdc.ORDER_CODE)));
        }
        if (e.getTransactionId() == null) e.transactionId(MDC.get(PaymentMdc.TRANSACTION_ID));
        if (e.getUserId() == null) e.userId(MDC.get(PaymentMdc.USER_ID));
        if (e.getUserEmail() == null) e.userEmail(MDC.get(PaymentMdc.USER_EMAIL));
    }

    /** Η IP του αιτήματος (η πραγματική, από τον Caddy) αν βρισκόμαστε μέσα σε αίτημα. */
    private static String clientIp() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a
                ? a.getRequest().getRemoteAddr() : null;
    }

    // ---------- Κύκλος ζωής ----------

    /** Τα indexes φτιάχνονται στο παρασκήνιο: αν η Mongo δεν είναι έτοιμη, το app ξεκινάει κανονικά. */
    @EventListener(ApplicationReadyEvent.class)
    public void createIndexes() {
        try {
            executor.execute(() -> {
                try {
                    writer.ensureIndexes(retentionDays);
                } catch (Throwable x) {
                    log.warn("Audit πληρωμών: δεν φτιάχτηκαν τα indexes της Mongo ({}). Θα ξαναδοκιμάσει στην επόμενη εκκίνηση.", x.toString());
                }
            });
        } catch (RejectedExecutionException ignored) {
            // αδύνατο στην εκκίνηση (άδεια ουρά)
        }
    }

    /** Στο σταμάτημα: λίγα δευτερόλεπτα για να γραφτούν όσες εγγραφές περιμένουν. */
    @PreDestroy
    void shutdown() throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
            log.warn("Audit πληρωμών: {} εγγραφές δεν γράφτηκαν στη Mongo πριν το σταμάτημα", executor.getQueue().size());
        }
    }
}
