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

/** Σελίδα «Σύλλογος»: αρχικά κείμενα, αλλαγή από admin, απαγόρευση για απλό χρήστη. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:about;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123"
})
@AutoConfigureMockMvc
class AboutFlowTest {

    @Autowired
    MockMvc mvc;

    @Test
    void adminEditsTeamPage() throws Exception {
        String user = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Φίλαθλος","email":"fan@test.gr","password":"password123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");
        String admin = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@test.gr","password":"AdminPass123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");

        // Πριν από κάθε αλλαγή: τα αρχικά κείμενα
        mvc.perform(get("/api/about").header("Authorization", user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.facts[0].value").value("1958"))
                .andExpect(jsonPath("$.history.length()").value(4))
                .andExpect(jsonPath("$.contact.phone").value(""))
                .andExpect(jsonPath("$.updatedAt").doesNotExist());

        String page = """
                {"facts":[{"label":"Γήπεδο","value":"Δημοτικό Τερψιθέας"}],
                 "intro":["  Πρώτη παράγραφος.  "],
                 "history":[{"year":"1958","title":"Η ίδρυση","text":"Κείμενο"}],
                 "values":[{"title":"Ήθος","text":"Σεβασμός"}],
                 "contact":{"phone":"+30 210 123 4567","email":"info@omada.gr","street":" Ηλέκτρας 5 ","postalCode":"16674",
                            "city":"Γλυφάδα","facebookUrl":"https://facebook.com/omada","instagramUrl":""}}""";

        // Απλός χρήστης: 403
        mvc.perform(put("/api/admin/about").header("Authorization", user)
                        .contentType(MediaType.APPLICATION_JSON).content(page))
                .andExpect(status().isForbidden());

        // Admin: αποθηκεύεται και φαίνεται σε όλους
        mvc.perform(put("/api/admin/about").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(page))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedAt").exists());
        mvc.perform(get("/api/about").header("Authorization", user))
                .andExpect(jsonPath("$.facts.length()").value(1))
                .andExpect(jsonPath("$.facts[0].value").value("Δημοτικό Τερψιθέας"))
                .andExpect(jsonPath("$.intro[0]").value("Πρώτη παράγραφος."))
                .andExpect(jsonPath("$.values[0].title").value("Ήθος"))
                .andExpect(jsonPath("$.contact.phone").value("+30 210 123 4567"))
                .andExpect(jsonPath("$.contact.street").value("Ηλέκτρας 5"));

        // Λάθος τηλέφωνο ή σύνδεσμος που δεν είναι https: 400
        mvc.perform(put("/api/admin/about").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"facts":[],"intro":[],"history":[],"values":[],"contact":{"phone":"καλέστε μας"}}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/about").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"facts":[],"intro":[],"history":[],"values":[],"contact":{"facebookUrl":"javascript:alert(1)"}}"""))
                .andExpect(status().isBadRequest());

        // Κενός τίτλος γεγονότος: 400
        mvc.perform(put("/api/admin/about").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"facts":[],"intro":[],"history":[{"year":"2000","title":""}],"values":[]}"""))
                .andExpect(status().isBadRequest());
    }
}
