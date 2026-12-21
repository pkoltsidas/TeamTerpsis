package gr.team.app.payment;

import com.fasterxml.jackson.databind.JsonNode;
import gr.team.app.audit.PaymentAudit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * Η επικοινωνία με τη Viva Wallet (Smart Checkout). Όλα τα URLs και τα πεδία της Viva είναι μόνο εδώ.
 * <p>
 * Ροή: φτιάχνουμε παραγγελία (order) → ο χρήστης πληρώνει στη σελίδα της Viva (η κάρτα δεν περνάει ποτέ
 * από εμάς) → η Viva τον γυρίζει στο Success URL του payment source με {@code ?t=<transactionId>} και
 * στέλνει και webhook. Σε κάθε περίπτωση <b>ρωτάμε τη Viva</b> για το transaction πριν μετρήσει η πληρωμή:
 * ούτε το URL ούτε το webhook (δεν είναι υπογεγραμμένο) είναι αρκετά από μόνα τους.
 * <p>
 * Ρυθμίσεις (στο .env): VIVA_ENV (demo / live), VIVA_CLIENT_ID, VIVA_CLIENT_SECRET, VIVA_SOURCE_CODE,
 * και για το webhook VIVA_MERCHANT_ID, VIVA_API_KEY. Χωρίς αυτά οι πληρωμές με κάρτα είναι απενεργοποιημένες.
 * <p>
 * <b>VIVA_ENV=fake</b> (μόνο για τοπικές δοκιμές, ποτέ σε server): καμία κλήση στη Viva. Η «σελίδα πληρωμής»
 * είναι η {@code /api/payments/fake/checkout} (βλ. FakeVivaController) και τα transactions κρατιούνται στη μνήμη.
 * Από εκεί και πέρα η ροή του app είναι ακριβώς η ίδια (Success URL → confirm → complete).
 */
@Component
public class VivaClient {

    private static final Logger log = LoggerFactory.getLogger(VivaClient.class);

    /** Τα transaction ids της Viva είναι GUID: δεν δεχόμαστε τίποτα άλλο (μπαίνει στο URL). */
    private static final Pattern TRANSACTION_ID = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private final String clientId;
    private final String clientSecret;
    private final String sourceCode;
    private final String merchantId;
    private final String apiKey;
    private final String accountsUrl;
    private final String apiUrl;
    private final String webUrl;
    private final RestClient http;

    private String token;
    private Instant tokenExpires = Instant.EPOCH;

    /** VIVA_ENV=fake: ψεύτικη Viva στη μνήμη, για τοπικές δοκιμές. */
    private final boolean fake;
    /** fake: orderCode → ποσό σε λεπτά. Οι κωδικοί ξεκινούν από την ώρα εκκίνησης, για να μη συμπέσουν με παλιούς. */
    private final Map<Long, Integer> fakeOrders = new ConcurrentHashMap<>();
    private final Map<String, VivaTransaction> fakeTransactions = new ConcurrentHashMap<>();
    private final AtomicLong fakeOrderCodes = new AtomicLong(System.currentTimeMillis());

    public VivaClient(@Value("${app.viva.environment:demo}") String environment,
                      @Value("${app.viva.client-id:}") String clientId,
                      @Value("${app.viva.client-secret:}") String clientSecret,
                      @Value("${app.viva.source-code:}") String sourceCode,
                      @Value("${app.viva.merchant-id:}") String merchantId,
                      @Value("${app.viva.api-key:}") String apiKey,
                      @Value("${app.viva.accounts-url:}") String accountsUrl,
                      @Value("${app.viva.api-url:}") String apiUrl,
                      @Value("${app.viva.web-url:}") String webUrl,
                      @Value("${APP_ON_SERVER:false}") boolean onServer,
                      PaymentAudit audit) {
        boolean live = "live".equalsIgnoreCase(environment.trim());
        this.fake = "fake".equalsIgnoreCase(environment.trim());
        // Σε server (APP_ON_SERVER=true, από το docker-compose) οι ψεύτικες πληρωμές θα έδιναν συνδρομή χωρίς χρήματα:
        // το backend δεν ξεκινάει καθόλου.
        if (fake && onServer) throw new IllegalStateException("VIVA_ENV=fake δεν επιτρέπεται σε server (μόνο τοπικά)");
        if (fake) log.warn("VIVA_ENV=fake: ΨΕΥΤΙΚΕΣ πληρωμές με κάρτα, μόνο για τοπικές δοκιμές. Ποτέ σε server!");
        // Τα *-url υπάρχουν μόνο για τα tests (ψεύτικος server της Viva)· κανονικά βγαίνουν από το VIVA_ENV.
        this.accountsUrl = or(accountsUrl, live ? "https://accounts.vivapayments.com" : "https://demo-accounts.vivapayments.com");
        this.apiUrl = or(apiUrl, live ? "https://api.vivapayments.com" : "https://demo-api.vivapayments.com");
        this.webUrl = or(webUrl, live ? "https://www.vivapayments.com" : "https://demo.vivapayments.com");
        this.clientId = clientId.trim();
        this.clientSecret = clientSecret.trim();
        this.sourceCode = sourceCode.trim();
        this.merchantId = merchantId.trim();
        this.apiKey = apiKey.trim();

        SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(5));
        timeouts.setReadTimeout(Duration.ofSeconds(15));
        // Buffering: ο interceptor του audit διαβάζει το body της απάντησης και μένει διαθέσιμο και για εμάς
        this.http = RestClient.builder()
                .requestFactory(new BufferingClientHttpRequestFactory(timeouts))
                .requestInterceptor(new VivaAuditInterceptor(audit))
                .build();
    }

    /** Αν λείπουν τα κλειδιά, το app δουλεύει κανονικά αλλά χωρίς πληρωμή με κάρτα. */
    public boolean isConfigured() {
        if (fake) return true;
        return !clientId.isEmpty() && !clientSecret.isEmpty() && !sourceCode.isEmpty();
    }

    /** Νέα παραγγελία· επιστρέφει τον κωδικό της (orderCode). Το ποσό πηγαίνει σε λεπτά του ευρώ. */
    public long createOrder(int amountCents, String email, String fullName, String description, String reference) {
        requireConfigured();
        if (fake) {
            long code = fakeOrderCodes.incrementAndGet();
            fakeOrders.put(code, amountCents);
            return code;
        }
        Map<String, Object> customer = new LinkedHashMap<>();
        customer.put("email", email);
        customer.put("fullName", fullName);
        customer.put("requestLang", "el-GR");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", amountCents);
        body.put("customerTrns", description);       // φαίνεται στον πελάτη
        body.put("merchantTrns", reference);         // για εμάς (το id της πληρωμής)
        body.put("customer", customer);
        body.put("sourceCode", sourceCode);
        body.put("paymentTimeout", 1800);            // 30 λεπτά για να ολοκληρώσει
        body.put("preauth", false);
        body.put("allowRecurring", false);

        JsonNode res = http.post().uri(apiUrl + "/checkout/v2/orders")
                .headers(h -> h.setBearerAuth(accessToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        if (res == null || !res.hasNonNull("orderCode")) throw new IllegalStateException("Η Viva δεν έδωσε orderCode");
        return res.get("orderCode").asLong();
    }

    /** Η σελίδα πληρωμής της Viva για την παραγγελία. */
    public String checkoutUrl(long orderCode) {
        // Σχετικό URL: τοπικά το ng serve προωθεί το /api στο backend
        if (fake) return "/api/payments/fake/checkout?ref=" + orderCode;
        return webUrl + "/web/checkout?ref=" + orderCode;
    }

    /** Το transaction όπως το βλέπει η Viva· κενό αν δεν υπάρχει ή αν το id δεν είναι έγκυρο. */
    public Optional<VivaTransaction> transaction(String transactionId) {
        requireConfigured();
        if (transactionId == null || !TRANSACTION_ID.matcher(transactionId).matches()) return Optional.empty();
        if (fake) return Optional.ofNullable(fakeTransactions.get(transactionId.toLowerCase()));
        try {
            JsonNode t = http.get().uri(apiUrl + "/checkout/v2/transactions/{id}", transactionId)
                    .headers(h -> h.setBearerAuth(accessToken()))
                    .retrieve()
                    .body(JsonNode.class);
            if (t == null || !t.hasNonNull("orderCode")) return Optional.empty();
            // Το ποσό του transaction είναι σε ευρώ (π.χ. 10.5): το κάνουμε λεπτά.
            int cents = new BigDecimal(t.path("amount").asText("0")).movePointRight(2).intValueExact();
            return Optional.of(new VivaTransaction(transactionId, t.get("orderCode").asLong(),
                    t.path("statusId").asText(""), cents));
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND || e.getStatusCode() == HttpStatus.BAD_REQUEST) return Optional.empty();
            throw e;
        }
    }

    /** Για την επιβεβαίωση του webhook URL: η Viva ζητάει να της επιστρέψουμε αυτό το κλειδί. */
    public Optional<String> webhookKey() {
        if (merchantId.isEmpty() || apiKey.isEmpty()) return Optional.empty();
        JsonNode res = http.get().uri(webUrl + "/api/messages/config/token")
                .headers(h -> h.setBasicAuth(merchantId, apiKey))
                .retrieve()
                .body(JsonNode.class);
        return Optional.ofNullable(res).map(r -> r.path("Key").asText(null));
    }

    // ---------- Ψεύτικη Viva (VIVA_ENV=fake) ----------

    public boolean isFake() {
        return fake;
    }

    /** fake: το ποσό της παραγγελίας (κενό αν δεν υπάρχει). */
    public Optional<Integer> fakeOrderAmount(long orderCode) {
        return fake ? Optional.ofNullable(fakeOrders.get(orderCode)) : Optional.empty();
    }

    /** fake: «πληρώνει» την παραγγελία με το ποσό που δίνεται και επιστρέφει το transaction id. */
    public String fakePay(long orderCode, int amountCents) {
        if (!fake || !fakeOrders.containsKey(orderCode)) throw new IllegalArgumentException("Η παραγγελία δεν βρέθηκε");
        String id = UUID.randomUUID().toString();
        fakeTransactions.put(id, new VivaTransaction(id, orderCode, "F", amountCents));
        return id;
    }

    // ---------- Βοηθητικά ----------

    /** OAuth2 (client credentials). Το token κρατιέται μέχρι λίγο πριν λήξει. */
    private synchronized String accessToken() {
        if (token != null && Instant.now().isBefore(tokenExpires)) return token;
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        JsonNode res = http.post().uri(accountsUrl + "/connect/token")
                .headers(h -> h.setBasicAuth(clientId, clientSecret))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(JsonNode.class);
        if (res == null || !res.hasNonNull("access_token")) throw new IllegalStateException("Η Viva δεν έδωσε access token");
        token = res.get("access_token").asText();
        tokenExpires = Instant.now().plusSeconds(Math.max(60, res.path("expires_in").asLong(3600) - 60));
        return token;
    }

    private static String or(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim().replaceAll("/+$", "");
    }

    private void requireConfigured() {
        if (!isConfigured()) throw new IllegalArgumentException("Οι πληρωμές με κάρτα δεν είναι ενεργές ακόμα");
    }

    /** statusId "F" = ολοκληρωμένη (χρεώθηκε η κάρτα). */
    public record VivaTransaction(String id, long orderCode, String statusId, int amountCents) {
        public boolean isPaid() { return "F".equals(statusId); }
    }
}
