package gr.team.app;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Τεχνικό επιτελείο: ο admin προσθέτει, ο χρήστης βλέπει μόνο τους ενεργούς, με σειρά ρόλου. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:staff;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123"
})
@AutoConfigureMockMvc
class StaffFlowTest {

    @Autowired
    MockMvc mvc;

    @Test
    void adminManagesStaff() throws Exception {
        String user = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Φίλαθλος","email":"fan@test.gr","password":"password123"}"""))
                .andExpect(jsonPath("$.user.id").value(org.hamcrest.Matchers.matchesPattern("US\\d{10}")))
                .andReturn().getResponse().getContentAsString(), "$.token");
        String admin = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@test.gr","password":"AdminPass123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");

        mvc.perform(post("/api/admin/staff").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Μαρία","lastName":"Ιατρού","role":"DOCTOR"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(org.hamcrest.Matchers.matchesPattern("SM\\d{10}")))
                .andExpect(jsonPath("$.roleLabel").value("Ιατρός"));
        String coach = JsonPath.read(mvc.perform(post("/api/admin/staff").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Γιάννης","lastName":"Προπονητής","role":"HEAD_COACH"}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(post("/api/admin/staff").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Κώστας","lastName":"Γυμναστής","role":"FITNESS_COACH","active":false}"""))
                .andExpect(status().isCreated());

        // Ο απλός χρήστης δεν προσθέτει
        mvc.perform(post("/api/admin/staff").header("Authorization", user).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Α","lastName":"Β","role":"DOCTOR"}"""))
                .andExpect(status().isForbidden());

        // Βλέπει μόνο τους ενεργούς, πρώτα τον προπονητή
        mvc.perform(get("/api/staff").header("Authorization", user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].role").value("HEAD_COACH"))
                .andExpect(jsonPath("$[1].role").value("DOCTOR"));

        // Αλλαγή και διαγραφή
        mvc.perform(put("/api/admin/staff/" + coach).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Γιάννης","lastName":"Νέος","role":"HEAD_COACH","photoUrl":"javascript:x"}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/admin/staff/" + coach).header("Authorization", admin))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/staff").header("Authorization", user))
                .andExpect(jsonPath("$.length()").value(1));
    }
}
