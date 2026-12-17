package gr.team.app;

import com.jayway.jsonpath.JsonPath;
import gr.team.app.payment.VivaClient;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Συνδρομή: πληρωμή με κάρτα (η Viva είναι ψεύτικη), επιβεβαίωση μία φορά μόνο, webhook,
 * λάθος ποσό, χειροκίνητη καταχώρηση και εικόνα του admin.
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

    @Autowired
    MockMvc mvc;

    @MockitoBean
    VivaClient viva;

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
                .andExpect(status().isBadRequest());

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
        mvc.perform(post("/api/admin/subscriptions/" + memberId + "/manual").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"months\":2,\"note\":\"Μετρητά\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(MEMBER + ".paidUntil").value(manualEnd))
                .andExpect(jsonPath("$.payments.length()").value(2))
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
}
