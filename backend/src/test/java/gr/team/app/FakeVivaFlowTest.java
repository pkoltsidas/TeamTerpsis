package gr.team.app;

import com.jayway.jsonpath.JsonPath;
import gr.team.app.audit.AuditWriter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** VIVA_ENV=fake: πληρωμή από άκρη σε άκρη χωρίς Viva, με την κανονική ροή του app. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:fakeviva;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123",
        "app.viva.environment=fake"
})
@AutoConfigureMockMvc
class FakeVivaFlowTest {

    private static final Pattern REDIRECT = Pattern.compile("^/payment/success\\?t=([0-9a-f-]{36})&s=(\\d+)$");

    @Autowired
    MockMvc mvc;

    /** Χωρίς πραγματική Mongo: οι εγγραφές του audit πάνε σε mock. */
    @MockitoBean
    AuditWriter auditWriter;

    @Test
    void memberPaysWithFakeViva() throws Exception {
        String user = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Τοπικό Μέλος","email":"local@test.gr","password":"password123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");

        mvc.perform(get("/api/me/subscription").header("Authorization", user))
                .andExpect(jsonPath("$.cardPayments").value(true));

        // Checkout → η ψεύτικη σελίδα πληρωμής (σχετικό URL, μέσα από το ng serve)
        String url = JsonPath.read(mvc.perform(post("/api/me/subscription/checkout").header("Authorization", user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkoutUrl").value(startsWith("/api/payments/fake/checkout?ref=")))
                .andReturn().getResponse().getContentAsString(), "$.checkoutUrl");
        String ref = url.substring(url.indexOf("ref=") + 4);
        mvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("10,00 €")));

        // Λάθος ποσό: η επιβεβαίωση απορρίπτεται με το κανονικό μήνυμα
        String wrong = mvc.perform(post("/api/payments/fake/pay").param("ref", ref).param("wrongAmount", "true"))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        mvc.perform(post("/api/me/subscription/confirm").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"transactionId\":\"" + transactionId(wrong) + "\"}"))
                .andExpect(status().isBadRequest());

        // Επιτυχής πληρωμή → Success URL με ?t= → confirm → ενεργή συνδρομή
        String ok = mvc.perform(post("/api/payments/fake/pay").param("ref", ref))
                .andExpect(status().isSeeOther())
                .andReturn().getResponse().getHeader("Location");
        mvc.perform(post("/api/me/subscription/confirm").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"transactionId\":\"" + transactionId(ok) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.payments.length()").value(1));

        // Δεύτερη πληρωμή μόνο με webhook (ο χρήστης έκλεισε τον browser)
        String url2 = JsonPath.read(mvc.perform(post("/api/me/subscription/checkout").header("Authorization", user))
                .andReturn().getResponse().getContentAsString(), "$.checkoutUrl");
        mvc.perform(post("/api/payments/fake/pay").param("ref", url2.substring(url2.indexOf("ref=") + 4)).param("webhookOnly", "true"))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", "/account?tab=subscription"));
        mvc.perform(get("/api/me/subscription").header("Authorization", user))
                .andExpect(jsonPath("$.payments.length()").value(2));

        mvc.perform(post("/api/payments/fake/cancel"))
                .andExpect(header().string("Location", "/payment/failure"));
        mvc.perform(get("/api/payments/fake/checkout").param("ref", "1")).andExpect(status().isNotFound());
    }

    private static String transactionId(String location) {
        Matcher m = REDIRECT.matcher(location);
        assertTrue(m.matches(), location);
        return m.group(1);
    }
}
