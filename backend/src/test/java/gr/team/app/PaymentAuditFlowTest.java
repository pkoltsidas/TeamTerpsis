package gr.team.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import gr.team.app.enums.AuditKind;
import gr.team.app.audit.AuditWriter;
import gr.team.app.audit.PaymentAuditEntry;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Audit πληρωμών με τον πραγματικό VivaClient απέναντι σε ψεύτικο server της Viva (στη μνήμη του test),
 * ώστε να περνάει από τον interceptor. Η Mongo είναι mock του AuditWriter.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:paymentaudit;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123",
        "app.viva.environment=demo",
        "app.viva.client-id=" + PaymentAuditFlowTest.CLIENT_ID,
        "app.viva.client-secret=" + PaymentAuditFlowTest.CLIENT_SECRET,
        "app.viva.source-code=1234",
        "app.viva.merchant-id=" + PaymentAuditFlowTest.MERCHANT_ID,
        "app.viva.api-key=" + PaymentAuditFlowTest.API_KEY
})
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PaymentAuditFlowTest {

    static final String CLIENT_ID = "audit-client";
    static final String CLIENT_SECRET = "SECRET-client-7f3a";
    static final String MERCHANT_ID = "merchant-42";
    static final String API_KEY = "SECRET-apikey-91bc";
    static final String ACCESS_TOKEN = "SECRET-token-55e1";
    static final String WEBHOOK_KEY = "SECRET-webhookkey-0d2f";
    static final String TX1 = "aaaaaaaa-1111-2222-3333-444444444444";
    static final String TX2 = "bbbbbbbb-1111-2222-3333-444444444444";

    // ---------- Ψεύτικη Viva ----------

    static HttpServer viva;
    static final AtomicLong orderCodes = new AtomicLong(9000);
    static final Map<Long, Integer> orders = new ConcurrentHashMap<>();
    static final Map<String, Long> transactions = new ConcurrentHashMap<>();

    @DynamicPropertySource
    static void vivaUrls(DynamicPropertyRegistry registry) throws IOException {
        if (viva == null) {
            viva = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            viva.createContext("/connect/token", ex -> reply(ex, "{\"access_token\":\"" + ACCESS_TOKEN + "\",\"expires_in\":3600}"));
            viva.createContext("/checkout/v2/orders", ex -> {
                String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                int amount = JsonPath.read(body, "$.amount");
                long code = orderCodes.incrementAndGet();
                orders.put(code, amount);
                reply(ex, "{\"orderCode\":" + code + "}");
            });
            viva.createContext("/checkout/v2/transactions/", ex -> {
                String id = ex.getRequestURI().getPath().substring("/checkout/v2/transactions/".length());
                Long code = transactions.get(id);
                if (code == null) {
                    ex.sendResponseHeaders(404, -1);
                    ex.close();
                    return;
                }
                String euros = BigDecimal.valueOf(orders.get(code)).movePointLeft(2).toPlainString();
                reply(ex, "{\"orderCode\":" + code + ",\"statusId\":\"F\",\"amount\":" + euros + "}");
            });
            viva.createContext("/api/messages/config/token", ex -> reply(ex, "{\"Key\":\"" + WEBHOOK_KEY + "\"}"));
            viva.start();
        }
        String base = "http://127.0.0.1:" + viva.getAddress().getPort();
        registry.add("app.viva.accounts-url", () -> base);
        registry.add("app.viva.api-url", () -> base);
        registry.add("app.viva.web-url", () -> base);
    }

    static void reply(HttpExchange ex, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(200, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    @AfterAll
    static void stopViva() {
        if (viva != null) viva.stop(0);
        viva = null;
    }

    // ---------- Tests ----------

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @MockitoBean
    AuditWriter writer;

    /** Πρώτο: το token της Viva κρατιέται στη μνήμη, οπότε μόνο η πρώτη πληρωμή του context το ζητάει. */
    @Test
    @Order(1)
    void fullPaymentIsAuditedInOrderWithoutSecrets() throws Exception {
        String user = register("audit@test.gr");
        long orderCode = checkout(user);
        transactions.put(TX1, orderCode);
        confirm(user, TX1);

        ArgumentCaptor<PaymentAuditEntry> flow = ArgumentCaptor.forClass(PaymentAuditEntry.class);
        verify(writer, timeout(5000).times(6)).write(flow.capture());
        List<PaymentAuditEntry> entries = flow.getAllValues();
        assertEquals(List.of(AuditKind.CHECKOUT_STARTED, AuditKind.VIVA_TOKEN, AuditKind.VIVA_CREATE_ORDER,
                        AuditKind.USER_RETURN, AuditKind.VIVA_GET_TRANSACTION, AuditKind.PAYMENT_COMPLETED),
                entries.stream().map(PaymentAuditEntry::getKind).toList());
        String paymentId = entries.get(0).getPaymentId();
        assertNotNull(paymentId);
        for (PaymentAuditEntry e : entries) {
            assertEquals(paymentId, e.getPaymentId(), e.getKind() + " χωρίς το paymentId");
            assertEquals(orderCode, e.getOrderCode(), e.getKind() + " χωρίς το orderCode");
            assertEquals("demo", e.getVivaEnvironment());
            assertNotNull(e.getCorrelationId());
        }
        assertEquals("COMPLETED", entries.get(3).getOutcome());
        assertEquals(TX1, entries.get(3).getTransactionId());
        assertEquals(200, entries.get(4).getResponse().status());
        assertNotNull(entries.get(4).getDurationMs());
        assertEquals("PAID", entries.get(5).getOutcome());

        // Τα μυστικά φαίνονται μόνο ως ***
        PaymentAuditEntry token = entries.get(1);
        assertEquals("Basic ***", token.getRequest().headers().get("Authorization"));
        assertEquals("***", ((Map<?, ?>) token.getResponse().body()).get("access_token"));
        assertEquals("Bearer ***", entries.get(2).getRequest().headers().get("Authorization"));
        assertEquals(1000, ((Map<?, ?>) entries.get(2).getRequest().body()).get("amount"));

        // Επιβεβαίωση webhook URL και webhook για την ίδια (ήδη πληρωμένη) πληρωμή
        mvc.perform(get("/api/payments/viva/webhook")).andExpect(status().isOk());
        mvc.perform(post("/api/payments/viva/webhook").with(r -> { r.setRemoteAddr("198.51.100.9"); return r; })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"EventTypeId\":1796,\"EventData\":{\"TransactionId\":\"" + TX1 + "\"}}"))
                .andExpect(status().isOk());

        ArgumentCaptor<PaymentAuditEntry> all = ArgumentCaptor.forClass(PaymentAuditEntry.class);
        verify(writer, timeout(5000).times(10)).write(all.capture());
        List<PaymentAuditEntry> everything = all.getAllValues();
        PaymentAuditEntry webhook = everything.stream().filter(e -> e.getKind() == AuditKind.WEBHOOK_EVENT).findFirst().orElseThrow();
        assertEquals("ALREADY_PAID", webhook.getOutcome());
        assertEquals("198.51.100.9", webhook.getClientIp());
        assertEquals(paymentId, webhook.getPaymentId());
        assertEquals(1796, ((Map<?, ?>) webhook.getRequest().body()).get("EventTypeId"));
        PaymentAuditEntry verifyUrl = everything.stream().filter(e -> e.getKind() == AuditKind.WEBHOOK_VERIFY).findFirst().orElseThrow();
        assertEquals("***", ((Map<?, ?>) verifyUrl.getResponse().body()).get("Key"));
        PaymentAuditEntry webhookKey = everything.stream().filter(e -> e.getKind() == AuditKind.VIVA_WEBHOOK_KEY).findFirst().orElseThrow();
        assertEquals("Basic ***", webhookKey.getRequest().headers().get("Authorization"));

        assertNoSecrets(json.writeValueAsString(everything));
    }

    /** Η Mongo δεν απαντά: η πληρωμή ολοκληρώνεται κανονικά και η εγγραφή πάει στο αρχείο (AUDIT_FALLBACK). */
    @Test
    @Order(2)
    void paymentCompletesWhenMongoIsDown(CapturedOutput output) throws Exception {
        doThrow(new DataAccessResourceFailureException("Η Mongo δεν απαντά")).when(writer).write(any());
        String user = register("nomongo@test.gr");
        long orderCode = checkout(user);
        transactions.put(TX2, orderCode);
        mvc.perform(post("/api/me/subscription/confirm").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"transactionId\":\"" + TX2 + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        long deadline = System.currentTimeMillis() + 5000;
        while (!output.getAll().contains("\"kind\":\"PAYMENT_COMPLETED\"") && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
        }
        String log = output.getAll();
        assertTrue(log.contains("AUDIT_FALLBACK"), "λείπει το AUDIT_FALLBACK");
        assertTrue(log.contains("\"kind\":\"PAYMENT_COMPLETED\""), "λείπει η εγγραφή PAYMENT_COMPLETED από το fallback");
        assertNoSecrets(log);
    }

    /** Το «Ιστορικό» του admin: μόνο ADMIN, 404 για άγνωστη πληρωμή, 503 (όχι 500) αν η Mongo δεν απαντά. */
    @Test
    @Order(3)
    void adminSeesPaymentHistory() throws Exception {
        String admin = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@test.gr\",\"password\":\"AdminPass123\"}"))
                .andReturn().getResponse().getContentAsString(), "$.token");
        String user = register("history@test.gr");
        String paymentId = JsonPath.read(mvc.perform(get("/api/admin/subscriptions").header("Authorization", admin))
                .andReturn().getResponse().getContentAsString(), "$.payments[0].id");

        PaymentAuditEntry stored = mock(PaymentAuditEntry.class);
        when(stored.getKind()).thenReturn(AuditKind.PAYMENT_COMPLETED);
        when(writer.findByPaymentId(paymentId, 500)).thenReturn(List.of(stored));
        mvc.perform(get("/api/admin/subscriptions/payments/" + paymentId + "/audit").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].kind").value("PAYMENT_COMPLETED"));
        mvc.perform(get("/api/admin/subscriptions/payments/" + paymentId + "/audit").header("Authorization", user))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/subscriptions/payments/PY-missing/audit").header("Authorization", admin))
                .andExpect(status().isNotFound());

        when(writer.findByPaymentId(paymentId, 500)).thenThrow(new DataAccessResourceFailureException("Η Mongo δεν απαντά"));
        mvc.perform(get("/api/admin/subscriptions/payments/" + paymentId + "/audit").header("Authorization", admin))
                .andExpect(status().isServiceUnavailable());
    }

    // ---------- Βοηθητικά ----------

    private static void assertNoSecrets(String text) {
        String basicClient = Base64.getEncoder().encodeToString((CLIENT_ID + ":" + CLIENT_SECRET).getBytes(StandardCharsets.UTF_8));
        String basicMerchant = Base64.getEncoder().encodeToString((MERCHANT_ID + ":" + API_KEY).getBytes(StandardCharsets.UTF_8));
        for (String secret : List.of(CLIENT_SECRET, API_KEY, ACCESS_TOKEN, WEBHOOK_KEY, basicClient, basicMerchant)) {
            assertFalse(text.contains(secret), "Μυστικό στο audit: " + secret);
        }
    }

    private String register(String email) throws Exception {
        return "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Μέλος Audit\",\"email\":\"" + email + "\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.token");
    }

    private long checkout(String user) throws Exception {
        String url = JsonPath.read(mvc.perform(post("/api/me/subscription/checkout").header("Authorization", user))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.checkoutUrl");
        return Long.parseLong(url.substring(url.indexOf("ref=") + 4));
    }

    private void confirm(String user, String tx) throws Exception {
        mvc.perform(post("/api/me/subscription/confirm").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"transactionId\":\"" + tx + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
    }
}
