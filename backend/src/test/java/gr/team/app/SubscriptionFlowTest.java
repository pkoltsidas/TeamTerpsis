package gr.team.app;

import com.jayway.jsonpath.JsonPath;
import gr.team.app.audit.AuditWriter;
import gr.team.app.enums.PaymentStatus;
import gr.team.app.payment.VivaClient;
import gr.team.app.repository.PaymentRepository;
import gr.team.app.payment.VivaClient.VivaTransaction;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Συνδρομή: πληρωμή με κάρτα (η Viva είναι ψεύτικη), επιβεβαίωση μία φορά μόνο, webhook,
 * λάθος ποσό (από τον χρήστη και από το webhook), χειροκίνητη καταχώρηση, εικόνα του admin,
 * ακύρωση πληρωμής από τον admin και όριο κλήσεων στο webhook.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:subscription;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123"
})
@AutoConfigureMockMvc
class SubscriptionFlowTest {

    static final String TX1 = "11111111-2222-3333-4444-555555555555";
    static final String TX2 = "66666666-7777-8888-9999-000000000000";
    /** Τα δύο tests μοιράζονται τη βάση: το μέλος βρίσκεται με το email του. */
    static final String MEMBER = "$.members[?(@.email == 'member@test.gr')]";
    static final String TX3 = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";
    static final String TX4 = "44444444-4444-4444-4444-444444444444";
    static final String TX5 = "55555555-5555-5555-5555-555555555555";
    static final String TX6 = "66666666-6666-6666-6666-666666666666";
    static final String REFUND_MEMBER = "$.members[?(@.email == 'refund@test.gr')]";
    static final String REFUND_PAYMENTS = "$.payments[?(@.userEmail == 'refund@test.gr')]";

    @Autowired
    PaymentRepository paymentRepository;

    @Autowired
    MockMvc mvc;

    @MockitoBean
    VivaClient viva;

    /** Χωρίς πραγματική Mongo: οι εγγραφές του audit πάνε σε mock. */
    @MockitoBean
    AuditWriter auditWriter;

    @Test
    void memberPaysMonthlySubscription() throws Exception {
        when(viva.isConfigured()).thenReturn(true);
        when(viva.checkoutUrl(anyLong())).thenAnswer(a -> "https://demo.vivapayments.com/web/checkout?ref=" + a.getArgument(0));
        when(viva.webhookKey()).thenReturn(Optional.of("viva-key"));

        String user = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Μέλος Ομάδας","email":"member@test.gr","password":"password123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");
        String admin = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@test.gr","password":"AdminPass123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Athens"));

        // Αρχικά: χωρίς συνδρομή, προεπιλεγμένο ποσό 10 €
        mvc.perform(get("/api/me/subscription").header("Authorization", user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthlyAmountCents").value(1000))
                .andExpect(jsonPath("$.paidUntil").doesNotExist())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.cardPayments").value(true))
                .andExpect(jsonPath("$.payments.length()").value(0));

        // Ο απλός χρήστης δεν αλλάζει το ποσό· ο admin το κάνει 15 €
        mvc.perform(put("/api/admin/subscriptions/settings").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"monthlyAmountCents\":1}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/subscriptions/settings").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"monthlyAmountCents\":50}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/subscriptions/settings").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"monthlyAmountCents\":1500}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthlyAmountCents").value(1500));

        // Πληρωμή: παραγγελία στη Viva με το νέο ποσό
        when(viva.createOrder(eq(1500), eq("member@test.gr"), eq("Μέλος Ομάδας"), anyString(), anyString())).thenReturn(1001L);
        mvc.perform(post("/api/me/subscription/checkout").header("Authorization", user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkoutUrl").value("https://demo.vivapayments.com/web/checkout?ref=1001"));

        // Η Viva λέει «δεν ολοκληρώθηκε»: τίποτα δεν αλλάζει
        when(viva.transaction(TX3)).thenReturn(Optional.of(new VivaTransaction(TX3, 1001L, "E", 1500)));
        mvc.perform(post("/api/me/subscription/confirm").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"transactionId\":\"" + TX3 + "\"}"))
                .andExpect(status().isBadRequest());

        // Επιστροφή από τη Viva: ολοκληρωμένη πληρωμή → ενεργή για έναν μήνα
        when(viva.transaction(TX1)).thenReturn(Optional.of(new VivaTransaction(TX1, 1001L, "F", 1500)));
        String firstEnd = today.plusMonths(1).minusDays(1).toString();
        mvc.perform(post("/api/me/subscription/confirm").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"transactionId\":\"" + TX1 + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.paidUntil").value(firstEnd))
                .andExpect(jsonPath("$.payments.length()").value(1))
                .andExpect(jsonPath("$.payments[0].method").value("VIVA"))
                .andExpect(jsonPath("$.payments[0].amountCents").value(1500));

        // Ξανά επιβεβαίωση και webhook για το ίδιο transaction: μετράει μόνο μία φορά
        mvc.perform(post("/api/me/subscription/confirm").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"transactionId\":\"" + TX1 + "\"}"))
                .andExpect(jsonPath("$.paidUntil").value(firstEnd))
                .andExpect(jsonPath("$.payments.length()").value(1));
        mvc.perform(post("/api/payments/viva/webhook").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"EventTypeId\":1796,\"EventData\":{\"TransactionId\":\"" + TX1 + "\",\"Amount\":999}}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/me/subscription").header("Authorization", user))
                .andExpect(jsonPath("$.paidUntil").value(firstEnd))
                .andExpect(jsonPath("$.payments.length()").value(1));

        // Δεύτερη παραγγελία, αλλά η Viva χρέωσε άλλο ποσό: δεν καταχωρείται
        when(viva.createOrder(anyInt(), anyString(), anyString(), anyString(), anyString())).thenReturn(1002L);
        mvc.perform(post("/api/me/subscription/checkout").header("Authorization", user)).andExpect(status().isOk());
        when(viva.transaction(TX2)).thenReturn(Optional.of(new VivaTransaction(TX2, 1002L, "F", 100)));
        mvc.perform(post("/api/me/subscription/confirm").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"transactionId\":\"" + TX2 + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Το ποσό της πληρωμής δεν ταιριάζει. Επικοινώνησε με τον σύλλογο."));

        // Webhook: επιβεβαίωση URL με το κλειδί της Viva, ανοιχτό χωρίς σύνδεση
        mvc.perform(get("/api/payments/viva/webhook"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.Key").value("viva-key"));

        // Ο admin καταχωρεί 2 μήνες με μετρητά: συνεχίζουν μετά τη συνδρομή που ήδη έχει
        List<String> ids = JsonPath.read(mvc.perform(get("/api/admin/subscriptions").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath(MEMBER + ".active").value(true))
                .andReturn().getResponse().getContentAsString(), MEMBER + ".userId");
        String memberId = ids.get(0);
        String manualEnd = today.plusMonths(1).plusMonths(2).minusDays(1).toString();
        // Κωδικός μέλους άλλου λογαριασμού / κενός: η πληρωμή δεν καταχωρείται
        mvc.perform(post("/api/admin/subscriptions/" + memberId + "/manual").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"months\":2,\"memberCode\":\"1000000000\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/subscriptions/" + memberId + "/manual").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"months\":2}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/subscriptions/" + memberId + "/manual").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"months\":2,\"note\":\"Μετρητά\",\"memberCode\":\"" + memberCode(user) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(MEMBER + ".paidUntil").value(manualEnd))
                .andExpect(jsonPath("$.payments[?(@.userEmail == 'member@test.gr')]", hasSize(2)))
                .andExpect(jsonPath("$.payments[0].method").value("MANUAL"))
                .andExpect(jsonPath("$.payments[0].amountCents").value(3000))
                .andExpect(jsonPath("$.payments[0].note").value("Μετρητά"));
        mvc.perform(post("/api/admin/subscriptions/" + memberId + "/manual").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"months\":13}"))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/me/subscription").header("Authorization", user))
                .andExpect(jsonPath("$.paidUntil").value(manualEnd))
                .andExpect(jsonPath("$.payments.length()").value(2));

        // Ο απλός χρήστης δεν βλέπει τις πληρωμές των άλλων
        mvc.perform(get("/api/admin/subscriptions").header("Authorization", user))
                .andExpect(status().isForbidden());
    }

    /** Webhook με λάθος ποσό: 200 (αλλιώς η Viva το ξαναστέλνει), αλλά η πληρωμή δεν καταχωρείται. */
    @Test
    void webhookWithWrongAmountIsAcknowledgedButNotRecorded() throws Exception {
        when(viva.isConfigured()).thenReturn(true);
        when(viva.checkoutUrl(anyLong())).thenReturn("https://demo.vivapayments.com/web/checkout?ref=3001");
        when(viva.createOrder(anyInt(), anyString(), anyString(), anyString(), anyString())).thenReturn(3001L);
        String user = register("Λάθος Ποσό", "wrongamount@test.gr");

        mvc.perform(post("/api/me/subscription/checkout").header("Authorization", user)).andExpect(status().isOk());
        when(viva.transaction(TX4)).thenReturn(Optional.of(new VivaTransaction(TX4, 3001L, "F", 1)));
        mvc.perform(post("/api/payments/viva/webhook").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"EventTypeId\":1796,\"EventData\":{\"TransactionId\":\"" + TX4 + "\"}}"))
                .andExpect(status().isOk());

        assertEquals(PaymentStatus.PENDING, paymentRepository.findAll().stream()
                .filter(p -> Long.valueOf(3001L).equals(p.getOrderCode())).findFirst().orElseThrow().getStatus());
        mvc.perform(get("/api/me/subscription").header("Authorization", user))
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.payments.length()").value(0));
    }

    /**
     * Ακύρωση από τον admin: η πληρωμή παύει να μετράει, οι πόντοι της φεύγουν, δεύτερη ακύρωση → 409,
     * και μια καθυστερημένη επιβεβαίωση από τη Viva δεν την ξαναζωντανεύει.
     */
    @Test
    void adminRefundsPayment() throws Exception {
        when(viva.isConfigured()).thenReturn(true);
        when(viva.checkoutUrl(anyLong())).thenReturn("https://demo.vivapayments.com/web/checkout?ref=4001");
        when(viva.createOrder(anyInt(), anyString(), anyString(), anyString(), anyString())).thenReturn(4001L);
        String user = register("Μέλος Επιστροφής", "refund@test.gr");
        String admin = admin();
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Athens"));
        String oneMonth = today.plusMonths(1).minusDays(1).toString();
        String twoMonths = today.plusMonths(2).minusDays(1).toString();

        // Κάρτα (1 μήνας) και μετά μετρητά (1 μήνας): και οι δύο στην ώρα τους → 2 × 20 πόντοι
        mvc.perform(post("/api/me/subscription/checkout").header("Authorization", user)).andExpect(status().isOk());
        int amount = amountOf(admin);
        when(viva.transaction(TX5)).thenReturn(Optional.of(new VivaTransaction(TX5, 4001L, "F", amount)));
        mvc.perform(post("/api/me/subscription/confirm").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"transactionId\":\"" + TX5 + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paidUntil").value(oneMonth));
        String memberId = JsonPath.<List<String>>read(mvc.perform(get("/api/admin/subscriptions").header("Authorization", admin))
                .andReturn().getResponse().getContentAsString(), REFUND_MEMBER + ".userId").get(0);
        mvc.perform(post("/api/admin/subscriptions/" + memberId + "/manual").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"months\":1,\"memberCode\":\"" + memberCode(user) + "\"}"))
                .andExpect(jsonPath(REFUND_MEMBER + ".paidUntil").value(twoMonths));
        mvc.perform(get("/api/me/rewards").header("Authorization", user)).andExpect(jsonPath("$.balance").value(40));

        String overview = mvc.perform(get("/api/admin/subscriptions").header("Authorization", admin))
                .andReturn().getResponse().getContentAsString();
        String manualId = JsonPath.<List<String>>read(overview, REFUND_PAYMENTS + "[?(@.method == 'MANUAL')].id").get(0);
        String cardId = JsonPath.<List<String>>read(overview, REFUND_PAYMENTS + "[?(@.method == 'VIVA')].id").get(0);

        // Μόνο ο admin ακυρώνει
        mvc.perform(post("/api/admin/subscriptions/payments/" + manualId + "/refund").header("Authorization", user))
                .andExpect(status().isForbidden());

        // Ακύρωση των μετρητών: η συνδρομή γυρίζει στον έναν μήνα, φεύγουν 20 πόντοι
        mvc.perform(post("/api/admin/subscriptions/payments/" + manualId + "/refund").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath(REFUND_MEMBER + ".paidUntil").value(oneMonth))
                .andExpect(jsonPath("$.payments[?(@.id == '" + manualId + "')].status").value("REFUNDED"));
        mvc.perform(get("/api/me/rewards").header("Authorization", user))
                .andExpect(jsonPath("$.balance").value(20))
                .andExpect(jsonPath("$.history[0].reason").value("PAYMENT_REFUNDED"))
                .andExpect(jsonPath("$.history[0].points").value(-20));

        // Δεύτερη ακύρωση της ίδιας πληρωμής → 409, οι πόντοι δεν ξαναφεύγουν
        mvc.perform(post("/api/admin/subscriptions/payments/" + manualId + "/refund").header("Authorization", admin))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/me/rewards").header("Authorization", user)).andExpect(jsonPath("$.balance").value(20));
        mvc.perform(post("/api/admin/subscriptions/payments/PY-missing/refund").header("Authorization", admin))
                .andExpect(status().isNotFound());

        // Ακύρωση και της κάρτας: χωρίς συνδρομή, χωρίς πόντους
        mvc.perform(post("/api/admin/subscriptions/payments/" + cardId + "/refund").header("Authorization", admin))
                .andExpect(status().isOk());
        mvc.perform(get("/api/me/subscription").header("Authorization", user))
                .andExpect(jsonPath("$.paidUntil").doesNotExist())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.payments.length()").value(0));
        mvc.perform(get("/api/me/rewards").header("Authorization", user)).andExpect(jsonPath("$.balance").value(0));

        // Επιστροφή στο Success URL ή webhook για το ίδιο transaction μετά την ακύρωση: μένει ακυρωμένη
        mvc.perform(post("/api/me/subscription/confirm").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"transactionId\":\"" + TX5 + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(post("/api/payments/viva/webhook").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"EventTypeId\":1796,\"EventData\":{\"TransactionId\":\"" + TX5 + "\"}}"))
                .andExpect(status().isOk());
        assertEquals(PaymentStatus.REFUNDED, paymentRepository.findById(cardId).orElseThrow().getStatus());
    }

    /** Το webhook είναι ανοιχτό: πάνω από 60 κλήσεις/λεπτό από μία IP → 429, χωρίς να ρωτηθεί η Viva. */
    @Test
    void webhookIsRateLimitedPerIp() throws Exception {
        when(viva.isConfigured()).thenReturn(true);
        String body = "{\"EventTypeId\":1796,\"EventData\":{\"TransactionId\":\"" + TX6 + "\"}}";
        for (int i = 0; i < 60; i++) {
            mvc.perform(post("/api/payments/viva/webhook").with(r -> { r.setRemoteAddr("203.0.113.7"); return r; })
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isOk());
        }
        mvc.perform(post("/api/payments/viva/webhook").with(r -> { r.setRemoteAddr("203.0.113.7"); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isTooManyRequests());
        verify(viva, times(60)).transaction(TX6);

        // Άλλη IP: δεν επηρεάζεται
        mvc.perform(post("/api/payments/viva/webhook").with(r -> { r.setRemoteAddr("203.0.113.8"); return r; })
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    /** Η ψεύτικη σελίδα πληρωμής υπάρχει μόνο με VIVA_ENV=fake. */
    @Test
    void fakeCheckoutIsNotAvailableWithRealViva() throws Exception {
        mvc.perform(get("/api/payments/fake/checkout").param("ref", "1")).andExpect(status().isNotFound());
        mvc.perform(post("/api/payments/fake/pay").param("ref", "1")).andExpect(status().isNotFound());
    }

    private String register(String fullName, String email) throws Exception {
        return "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + fullName + "\",\"email\":\"" + email + "\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.token");
    }

    private String admin() throws Exception {
        return "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@test.gr","password":"AdminPass123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");
    }

    /** Το τρέχον μηνιαίο ποσό (το αλλάζει το πρώτο test, και τα tests μοιράζονται τη βάση). */
    private int amountOf(String admin) throws Exception {
        return JsonPath.read(mvc.perform(get("/api/admin/subscriptions").header("Authorization", admin))
                .andReturn().getResponse().getContentAsString(), "$.monthlyAmountCents");
    }

    @Test
    void cardPaymentsDisabledWithoutVivaKeys() throws Exception {
        when(viva.isConfigured()).thenReturn(false);
        String user = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Χωρίς Κάρτα","email":"nocard@test.gr","password":"password123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");

        mvc.perform(get("/api/me/subscription").header("Authorization", user))
                .andExpect(jsonPath("$.cardPayments").value(false));
        mvc.perform(post("/api/me/subscription/checkout").header("Authorization", user))
                .andExpect(status().isBadRequest());
        verify(viva, never()).createOrder(anyInt(), anyString(), anyString(), anyString(), anyString());
    }

    private String memberCode(String userToken) throws Exception {
        return JsonPath.read(mvc.perform(get("/api/me/member-code").header("Authorization", userToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.memberCode");
    }
}
