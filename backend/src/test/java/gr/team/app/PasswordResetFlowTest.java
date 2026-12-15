package gr.team.app;

import com.jayway.jsonpath.JsonPath;
import gr.team.app.mail.EmailMessage;
import gr.team.app.mail.EmailSender;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Email καλωσορίσματος και «ξέχασα τον κωδικό» από άκρη σε άκρη. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:reset;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123",
        "app.frontend-url=https://app.test.gr/"
})
@AutoConfigureMockMvc
class PasswordResetFlowTest {

    /** Κρατάει τα email αντί να τα στέλνει. */
    @TestConfiguration
    static class CapturingMail {
        static final List<EmailMessage> SENT = new CopyOnWriteArrayList<>();

        @Bean
        @Primary
        EmailSender capturingSender() {
            return SENT::add;
        }
    }

    private static final Pattern LINK = Pattern.compile("https://app\\.test\\.gr/reset-password\\?token=([A-Za-z0-9_-]+)");

    @Autowired
    MockMvc mvc;

    @Test
    void welcomeEmailAndPasswordReset() throws Exception {
        String bearer = "Bearer " + JsonPath.read(json(post("/api/auth/register"), """
                {"fullName":"Νίκος <b>Π</b>","email":"Nikos@Test.gr","password":"password123"}""")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.token");

        EmailMessage welcome = awaitEmail(m -> m.subject().startsWith("Καλώς ήρθες"));
        assertThat(welcome.to()).isEqualTo("nikos@test.gr");
        assertThat(welcome.html()).contains("Νίκος &lt;b&gt;Π&lt;/b&gt;").doesNotContain("<b>Π</b>");

        // Άγνωστο email: ίδια απάντηση, κανένα email
        json(post("/api/auth/password/forgot"), """
                {"email":"nobody@test.gr"}""").andExpect(status().isAccepted());

        json(post("/api/auth/password/forgot"), """
                {"email":"NIKOS@test.gr"}""").andExpect(status().isAccepted());
        EmailMessage reset = awaitEmail(m -> m.subject().equals("Αλλαγή κωδικού"));
        assertThat(reset.to()).isEqualTo("nikos@test.gr");
        Matcher link = LINK.matcher(reset.text());
        assertThat(link.find()).isTrue();
        String token = link.group(1);

        // Δεύτερο αίτημα αμέσως μετά: αγνοείται (όχι spam), ο πρώτος σύνδεσμος ισχύει ακόμα
        json(post("/api/auth/password/forgot"), """
                {"email":"nikos@test.gr"}""").andExpect(status().isAccepted());
        Thread.sleep(300);
        assertThat(CapturingMail.SENT).filteredOn(m -> m.subject().equals("Αλλαγή κωδικού")).hasSize(1);
        assertThat(CapturingMail.SENT).noneMatch(m -> m.to().equals("nobody@test.gr"));

        json(post("/api/auth/password/reset/verify"), "{\"token\":\"wrong-token\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RESET_LINK"));
        json(post("/api/auth/password/reset/verify"), "{\"token\":\"" + token + "\"}").andExpect(status().isNoContent());

        json(post("/api/auth/password/reset"), "{\"token\":\"" + token + "\",\"newPassword\":\"short\"}")
                .andExpect(status().isBadRequest());
        json(post("/api/auth/password/reset"), "{\"token\":\"" + token + "\",\"newPassword\":\"password123\"}")
                .andExpect(status().isBadRequest()); // ίδιος με τον τρέχοντα

        Thread.sleep(1100); // τα JWT μετράνε σε δευτερόλεπτα
        json(post("/api/auth/password/reset"), "{\"token\":\"" + token + "\",\"newPassword\":\"brand-new-pass\"}")
                .andExpect(status().isNoContent());

        // Μίας χρήσης
        json(post("/api/auth/password/reset"), "{\"token\":\"" + token + "\",\"newPassword\":\"another-pass-1\"}")
                .andExpect(status().isBadRequest());
        // Οι παλιές συνδέσεις ακυρώθηκαν
        mvc.perform(get("/api/me").header("Authorization", bearer)).andExpect(status().isUnauthorized());
        // Ο παλιός κωδικός δεν δουλεύει, ο νέος ναι
        json(post("/api/auth/login"), """
                {"email":"nikos@test.gr","password":"password123"}""").andExpect(status().isUnauthorized());
        String newBearer = "Bearer " + JsonPath.read(json(post("/api/auth/login"), """
                {"email":"nikos@test.gr","password":"brand-new-pass"}""")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.token");
        mvc.perform(get("/api/me").header("Authorization", newBearer)).andExpect(status().isOk());

        EmailMessage changed = awaitEmail(m -> m.subject().equals("Ο κωδικός σου άλλαξε"));
        assertThat(changed.text()).contains("αποσυνδέθηκες από όλες τις συσκευές");
    }

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,
                               String body) throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /** Τα email φεύγουν ασύγχρονα μετά το commit. */
    private static EmailMessage awaitEmail(Predicate<EmailMessage> p) throws InterruptedException {
        for (int i = 0; i < 50; i++) {
            for (EmailMessage m : CapturingMail.SENT) if (p.test(m)) return m;
            Thread.sleep(100);
        }
        throw new AssertionError("Δεν στάλθηκε το αναμενόμενο email. Στάλθηκαν: " + CapturingMail.SENT);
    }
}
