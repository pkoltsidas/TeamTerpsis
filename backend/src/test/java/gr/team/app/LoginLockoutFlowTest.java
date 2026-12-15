package gr.team.app;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 5 λάθος κωδικοί → 429 και ούτε ο σωστός κωδικός περνάει μέχρι να λήξει το κλείδωμα. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:lockout;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123"
})
@AutoConfigureMockMvc
class LoginLockoutFlowTest {

    @Autowired
    MockMvc mvc;

    private ResultActions login(String password) throws Exception {
        return login("admin@test.gr", password, "127.0.0.1");
    }

    private ResultActions login(String email, String password, String ip) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .with(r -> { r.setRemoteAddr(ip); return r; })
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    @Test
    void locksAfterFiveWrongPasswords() throws Exception {
        login("wrong").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Λάθος email ή κωδικός. Απομένουν 4 προσπάθειες."));
        // Επιτυχία μηδενίζει τον μετρητή
        login("AdminPass123").andExpect(status().isOk());

        for (int i = 0; i < 4; i++) login("wrong").andExpect(status().isUnauthorized());
        login("wrong").andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "300"))
                .andExpect(jsonPath("$.retryAfterSeconds").value(300));

        login("AdminPass123").andExpect(status().isTooManyRequests());
        // Από άλλη IP ο χρήστης μπαίνει κανονικά: κανείς δεν μπορεί να τον κλειδώσει απ' έξω
        login("admin@test.gr", "AdminPass123", "10.1.1.1").andExpect(status().isOk());
    }

    @Test
    void unknownEmailGetsSameAnswerAsWrongPassword() throws Exception {
        login("nobody@test.gr", "wrong", "10.2.2.2").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Λάθος email ή κωδικός. Απομένουν 4 προσπάθειες."));
    }
}
