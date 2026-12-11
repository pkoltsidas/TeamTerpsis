package gr.team.app;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Ρυθμίσεις λογαριασμού: όνομα/email, κωδικός, φωτογραφία, διαγραφή. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:account;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123"
})
@AutoConfigureMockMvc
class AccountFlowTest {

    /** Το ελάχιστο έγκυρο PNG header (αρκεί για τον έλεγχο τύπου). */
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};

    @Autowired
    MockMvc mvc;

    @Test
    void userManagesOwnAccount() throws Exception {
        String token = JsonPath.read(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Νίκος","email":"nikos@test.gr","password":"password123"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.avatarUrl").doesNotExist())
                .andReturn().getResponse().getContentAsString(), "$.token");
        String bearer = "Bearer " + token;

        // Αλλαγή μόνο ονόματος: δεν θέλει κωδικό
        mvc.perform(put("/api/me").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Νίκος Παπάς","email":"nikos@test.gr"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.fullName").value("Νίκος Παπάς"));

        // Αλλαγή email χωρίς κωδικό: 400
        mvc.perform(put("/api/me").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Νίκος Παπάς","email":"new@test.gr"}"""))
                .andExpect(status().isBadRequest());

        // Με σωστό κωδικό: νέο token, το παλιό δεν ισχύει πια
        String newBearer = "Bearer " + JsonPath.read(mvc.perform(put("/api/me").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Νίκος Παπάς","email":"new@test.gr","currentPassword":"password123"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("new@test.gr"))
                .andReturn().getResponse().getContentAsString(), "$.token");
        mvc.perform(get("/api/me").header("Authorization", bearer)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").header("Authorization", newBearer)).andExpect(status().isOk());

        // Κωδικός: λάθος τρέχων → 400 (όχι 401), σωστός → 204, μετά σύνδεση με τον νέο
        mvc.perform(put("/api/me/password").header("Authorization", newBearer).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"wrong-one","newPassword":"newpassword456"}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/me/password").header("Authorization", newBearer).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"password123","newPassword":"newpassword456"}"""))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"new@test.gr","password":"newpassword456"}"""))
                .andExpect(status().isOk());

        // Φωτογραφία: όχι-εικόνα → 400, PNG → ok και διαβάζεται πίσω
        mvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/me/avatar")
                        .file(new MockMultipartFile("file", "x.png", "image/png", "not an image at all".getBytes()))
                        .header("Authorization", newBearer))
                .andExpect(status().isBadRequest());
        String avatarUrl = JsonPath.read(mvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/me/avatar")
                        .file(new MockMultipartFile("file", "me.png", "image/png", PNG))
                        .header("Authorization", newBearer))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.avatarUrl");
        mvc.perform(get(avatarUrl.substring(0, avatarUrl.indexOf('?'))).header("Authorization", newBearer))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG));
        mvc.perform(delete("/api/me/avatar").header("Authorization", newBearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").doesNotExist());

        // Διαγραφή λογαριασμού: λάθος κωδικός → 400, σωστός → 204, μετά το token δεν ισχύει
        mvc.perform(post("/api/me/delete").header("Authorization", newBearer).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password":"wrong-one"}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/me/delete").header("Authorization", newBearer).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password":"newpassword456"}"""))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/me").header("Authorization", newBearer)).andExpect(status().isUnauthorized());
    }
}
