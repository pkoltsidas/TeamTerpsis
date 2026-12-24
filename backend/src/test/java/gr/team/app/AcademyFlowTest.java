package gr.team.app;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Ακαδημία: δημόσια σελίδα χωρίς σύνδεση, διαχείριση μόνο από τον admin,
 * ανακοινώσεις ανά ενότητα (ομάδα / ακαδημία) και άδειασμα του cache σε κάθε αλλαγή.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:academy;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123"
})
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AcademyFlowTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    String admin;
    String user;

    @BeforeEach
    void login() throws Exception {
        admin = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@test.gr","password":"AdminPass123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");
        user = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Γονέας","email":"parent@test.gr","password":"password123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder b, String token, String body) {
        if (token != null) b = b.header("Authorization", token);
        return b.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String create(String url, String body) throws Exception {
        return JsonPath.read(mvc.perform(json(post(url), admin, body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    @Test
    void publicReadsAdminWrites() throws Exception {
        // Χωρίς σύνδεση: η σελίδα ανοίγει (και άδεια)
        mvc.perform(get("/api/academy")).andExpect(status().isOk())
                .andExpect(jsonPath("$.groups.length()").value(0))
                .andExpect(jsonPath("$.intro").value(nullValue()));
        mvc.perform(get("/api/academy/matches")).andExpect(status().isOk());

        String group = "{\"name\":\"Κ12\"}";
        // Αλλαγές χωρίς token → 401, με απλό χρήστη → 403
        mvc.perform(json(post("/api/admin/academy/groups"), null, group)).andExpect(status().isUnauthorized());
        mvc.perform(json(put("/api/admin/academy/settings"), null, "{}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/admin/academy/groups/AG0000000000")).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/admin/academy/groups"), user, group)).andExpect(status().isForbidden());
        mvc.perform(json(put("/api/admin/academy/settings"), user, "{}")).andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/academy/groups/AG0000000000").header("Authorization", user)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/academy/groups").header("Authorization", user)).andExpect(status().isForbidden());
    }

    @Test
    void groupsCoachesAndSessions() throws Exception {
        String k12 = create("/api/admin/academy/groups", """
                {"name":"Κ12","birthYearFrom":2013,"birthYearTo":2014,"description":"Προαγωνιστικό",
                 "sessions":[{"day":"WEDNESDAY","start":"18:00","end":"19:30","venue":"Γήπεδο Τερψιθέας"},
                             {"day":"MONDAY","start":"17:30","end":"19:00"}]}""");
        String k10 = create("/api/admin/academy/groups", """
                {"name":"Κ10","birthYearFrom":2016,"birthYearTo":2016,
                 "sessions":[{"day":"TUESDAY","start":"17:00","end":"18:00"}]}""");
        String hidden = create("/api/admin/academy/groups", """
                {"name":"Κ8","active":false}""");
        org.hamcrest.MatcherAssert.assertThat(k12, matchesPattern("AG\\d{10}"));

        // Ίδιο όνομα → 409· λήξη πριν την έναρξη → 400· «από» μετά το «έως» → 400
        mvc.perform(json(post("/api/admin/academy/groups"), admin, "{\"name\":\"κ12\"}")).andExpect(status().isConflict());
        mvc.perform(json(post("/api/admin/academy/groups"), admin, """
                {"name":"Κ14","sessions":[{"day":"MONDAY","start":"19:00","end":"18:00"}]}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/admin/academy/groups"), admin, """
                {"name":"Κ14","birthYearFrom":2012,"birthYearTo":2010}""")).andExpect(status().isBadRequest());

        // Σειρά: πρώτα το Κ10
        mvc.perform(json(put("/api/admin/academy/groups/order"), admin, "{\"ids\":[\"" + k10 + "\",\"" + k12 + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Κ10"))
                .andExpect(jsonPath("$[2].name").value("Κ8"));

        String coach = create("/api/admin/academy/coaches", """
                {"firstName":"Νίκος","lastName":"Προπονητής","role":"Υπεύθυνος ακαδημίας","groupIds":["%s","%s"]}"""
                .formatted(k12, hidden));
        org.hamcrest.MatcherAssert.assertThat(coach, matchesPattern("AC\\d{10}"));
        create("/api/admin/academy/coaches", """
                {"firstName":"Άλλος","lastName":"Ανενεργός","active":false,"groupIds":["%s"]}""".formatted(k12));
        mvc.perform(json(post("/api/admin/academy/coaches"), admin, """
                {"firstName":"Α","lastName":"Β","photoUrl":"http://x"}""")).andExpect(status().isBadRequest());

        mvc.perform(get("/api/academy"))
                .andExpect(status().isOk())
                // Μόνο τα ενεργά, με τη σειρά τους
                .andExpect(jsonPath("$.groups.length()").value(2))
                .andExpect(jsonPath("$.groups[0].name").value("Κ10"))
                .andExpect(jsonPath("$.groups[0].birthYears").value("2016"))
                .andExpect(jsonPath("$.groups[0].coaches.length()").value(0))
                .andExpect(jsonPath("$.groups[1].name").value("Κ12"))
                .andExpect(jsonPath("$.groups[1].birthYears").value("2013–2014"))
                // Ώρες: Δευτέρα πριν την Τετάρτη
                .andExpect(jsonPath("$.groups[1].sessions.length()").value(2))
                .andExpect(jsonPath("$.groups[1].sessions[0].day").value("MONDAY"))
                .andExpect(jsonPath("$.groups[1].sessions[0].dayLabel").value("Δευτέρα"))
                .andExpect(jsonPath("$.groups[1].sessions[0].start").value("17:30"))
                .andExpect(jsonPath("$.groups[1].sessions[1].venue").value("Γήπεδο Τερψιθέας"))
                .andExpect(jsonPath("$.groups[1].coaches.length()").value(1))
                .andExpect(jsonPath("$.groups[1].coaches[0].fullName").value("Νίκος Προπονητής"))
                // Μόνο ο ενεργός προπονητής, χωρίς το ανενεργό τμήμα
                .andExpect(jsonPath("$.coaches.length()").value(1))
                .andExpect(jsonPath("$.coaches[0].groupNames", contains("Κ12")));

        // Νέες ώρες: αντικαθιστούν τις παλιές
        mvc.perform(json(put("/api/admin/academy/groups/" + k12), admin, """
                {"name":"Κ12","sessions":[{"day":"FRIDAY","start":"18:00","end":"19:00"}]}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessions.length()").value(1));
        mvc.perform(get("/api/academy"))
                .andExpect(jsonPath("$.groups[1].sessions.length()").value(1))
                .andExpect(jsonPath("$.groups[1].sessions[0].dayLabel").value("Παρασκευή"));

        // Διαγραφή τμήματος χωρίς αγώνες: ο προπονητής μένει
        mvc.perform(delete("/api/admin/academy/groups/" + hidden).header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/academy/coaches").header("Authorization", admin))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void matchesScoresAndOutcome() throws Exception {
        String k12 = create("/api/admin/academy/groups", "{\"name\":\"Κ12\"}");
        String k10 = create("/api/admin/academy/groups", "{\"name\":\"Κ10\"}");
        Instant past = Instant.now().minus(3, ChronoUnit.DAYS);
        Instant future = Instant.now().plus(3, ChronoUnit.DAYS);

        // Τελειωμένος χωρίς σκορ → 400
        mvc.perform(json(post("/api/admin/academy/matches"), admin, """
                {"groupId":"%s","opponent":"Άρης Βούλας","kickoff":"%s","home":true,"status":"FINISHED"}"""
                .formatted(k12, past))).andExpect(status().isBadRequest());

        String win = create("/api/admin/academy/matches", """
                {"groupId":"%s","opponent":"Άρης Βούλας","kickoff":"%s","home":true,"status":"FINISHED","ourGoals":3,"theirGoals":1}"""
                .formatted(k12, past));
        org.hamcrest.MatcherAssert.assertThat(win, matchesPattern("AM\\d{10}"));
        create("/api/admin/academy/matches", """
                {"groupId":"%s","opponent":"Ηλιούπολη","kickoff":"%s","home":false,"status":"FINISHED","ourGoals":2,"theirGoals":2}"""
                .formatted(k10, past.minus(1, ChronoUnit.DAYS)));
        String loss = create("/api/admin/academy/matches", """
                {"groupId":"%s","opponent":"Αργυρούπολη","kickoff":"%s","home":false,"status":"FINISHED","ourGoals":0,"theirGoals":1}"""
                .formatted(k12, past.minus(2, ChronoUnit.DAYS)));
        create("/api/admin/academy/matches", """
                {"groupId":"%s","opponent":"Βάρκιζα","kickoff":"%s","home":true,"status":"SCHEDULED","competition":"Φιλικό"}"""
                .formatted(k12, future));

        mvc.perform(get("/api/academy"))
                .andExpect(jsonPath("$.upcoming.length()").value(1))
                .andExpect(jsonPath("$.upcoming[0].opponent").value("Βάρκιζα"))
                .andExpect(jsonPath("$.upcoming[0].outcome").value(nullValue()))
                .andExpect(jsonPath("$.upcoming[0].competition").value("Φιλικό"))
                .andExpect(jsonPath("$.results.length()").value(3))
                .andExpect(jsonPath("$.results[0].outcome").value("WIN"))
                .andExpect(jsonPath("$.results[0].groupName").value("Κ12"))
                .andExpect(jsonPath("$.results[1].outcome").value("DRAW"))
                .andExpect(jsonPath("$.results[2].outcome").value("LOSS"));

        // Όλοι, νεότεροι πρώτα· ή μόνο ενός τμήματος
        mvc.perform(get("/api/academy/matches"))
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].opponent").value("Βάρκιζα"));
        mvc.perform(get("/api/academy/matches").param("group", k10))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].groupName").value("Κ10"));

        // Τμήμα με αγώνες δεν σβήνεται
        mvc.perform(delete("/api/admin/academy/groups/" + k12).header("Authorization", admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Το τμήμα έχει αγώνες: σβήσε τους πρώτα ή κάνε το ανενεργό"));

        // Ανενεργό τμήμα: οι αγώνες του κρύβονται
        mvc.perform(json(put("/api/admin/academy/groups/" + k12), admin, "{\"name\":\"Κ12\",\"active\":false}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/academy/matches")).andExpect(jsonPath("$.length()").value(1));

        // Αλλαγή αγώνα και διαγραφή
        mvc.perform(delete("/api/admin/academy/matches/" + loss).header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/academy/matches").header("Authorization", admin)).andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void settingsAndCacheEvict() throws Exception {
        mvc.perform(get("/api/academy")).andExpect(jsonPath("$.registrationUrl").value(nullValue()));

        // Μόνο https://
        mvc.perform(json(put("/api/admin/academy/settings"), admin, """
                {"intro":"Καλώς ήρθατε","registrationUrl":"http://academy.example.com"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.registrationUrl").exists());

        mvc.perform(json(put("/api/admin/academy/settings"), admin, """
                {"intro":"Καλώς ήρθατε","registrationUrl":"https://academy.example.com","contactPhone":"2100000000","contactEmail":"academy@example.com"}"""))
                .andExpect(status().isOk());
        // Το cache άδειασε: το επόμενο GET δείχνει την αλλαγή
        mvc.perform(get("/api/academy"))
                .andExpect(jsonPath("$.intro").value("Καλώς ήρθατε"))
                .andExpect(jsonPath("$.registrationUrl").value("https://academy.example.com"))
                .andExpect(jsonPath("$.contactEmail").value("academy@example.com"));

        String g = create("/api/admin/academy/groups", "{\"name\":\"Κ12\"}");
        mvc.perform(get("/api/academy")).andExpect(jsonPath("$.groups.length()").value(1));
        mvc.perform(get("/api/academy/matches")).andExpect(jsonPath("$.length()").value(0));
        create("/api/admin/academy/matches", """
                {"groupId":"%s","opponent":"Βάρκιζα","kickoff":"%s","home":true,"status":"SCHEDULED"}"""
                .formatted(g, Instant.now().plus(1, ChronoUnit.DAYS)));
        mvc.perform(get("/api/academy/matches")).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/academy")).andExpect(jsonPath("$.upcoming.length()").value(1));
    }

    @Test
    void announcementsBySection() throws Exception {
        // Παλιά γραμμή, γραμμένη χωρίς τη στήλη section → TEAM (από το default της στήλης)
        String adminId = jdbc.queryForObject("select id from app_users where email = 'admin@test.gr'", String.class);
        jdbc.update("insert into announcements (id, title, body, pinned, author_id, created_at) values (?, ?, ?, false, ?, ?)",
                "AN0000000001", "Παλιά", "Κείμενο", adminId, java.sql.Timestamp.from(Instant.now().minusSeconds(60)));

        mvc.perform(json(post("/api/admin/announcements"), admin, """
                {"title":"Ομάδα","body":"Κείμενο","pinned":false}""")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.section").value("TEAM"));
        mvc.perform(json(post("/api/admin/announcements"), admin, """
                {"title":"Ακαδημία","body":"Κείμενο","pinned":true,"section":"ACADEMY"}""")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.section").value("ACADEMY"));

        // «Νέα» (χωρίς section) και αρχική: μόνο της ομάδας
        mvc.perform(get("/api/announcements"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Ομάδα", "Παλιά")))
                .andExpect(jsonPath("$[*].section", everyItem(is("TEAM"))));
        mvc.perform(get("/api/home"))
                .andExpect(jsonPath("$.latestAnnouncements[*].title", not(hasItem("Ακαδημία"))));
        // Της ακαδημίας μόνο με το φίλτρο
        mvc.perform(get("/api/announcements").param("section", "ACADEMY"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Ακαδημία"));
    }
}
