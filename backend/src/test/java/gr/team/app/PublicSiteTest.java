package gr.team.app;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Δημόσιο site: οι σελίδες ενημέρωσης ανοίγουν χωρίς σύνδεση (μόνο GET), όλα τα άλλα θέλουν σύνδεση.
 * Η ηλικία των παικτών φαίνεται μόνο στα μέλη.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:publicsite;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123"
})
@AutoConfigureMockMvc
class PublicSiteTest {

    static final LocalDate BIRTH = LocalDate.of(2000, 3, 15);

    @Autowired
    MockMvc mvc;

    static String admin;
    static String member;
    static String playerId;
    static String matchId;
    static String announcementId;

    /** Μία φορά: ομάδες, αγώνας, ανακοίνωση, παίκτης με ημερομηνία γέννησης, ένα μέλος. */
    @BeforeEach
    void data() throws Exception {
        if (admin != null) return;
        admin = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@test.gr","password":"AdminPass123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");
        member = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Μέλος","email":"public-member@test.gr","password":"password123"}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.token");
        String us = create("/api/admin/teams", "{\"name\":\"Εμείς\",\"ourTeam\":true}");
        String them = create("/api/admin/teams", "{\"name\":\"Αντίπαλος\",\"ourTeam\":false}");
        matchId = create("/api/admin/matches", """
                {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"2027-01-10T15:00:00","round":1}""".formatted(us, them));
        announcementId = create("/api/admin/announcements", "{\"title\":\"Νέα\",\"body\":\"Κείμενο\"}");
        playerId = create("/api/admin/players", """
                {"firstName":"Νίκος","lastName":"Παπαδόπουλος","shirtNumber":9,"position":"FORWARD","birthDate":"%s"}""".formatted(BIRTH));
    }

    private String create(String url, String json) throws Exception {
        return JsonPath.read(mvc.perform(post(url).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private List<String> publicUrls() {
        return List.of("/api/home", "/api/about", "/api/announcements", "/api/announcements/" + announcementId,
                "/api/matches", "/api/matches/" + matchId, "/api/standings", "/api/teams",
                "/api/players", "/api/players/" + playerId, "/api/players/stats", "/api/players/stats/overview",
                "/api/staff", "/api/sponsors");
    }

    @Test
    void publicPagesOpenWithoutLogin() throws Exception {
        for (String url : publicUrls()) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
    }

    /** Άκυρο ή ληγμένο token: στα ανοιχτά ο χρήστης είναι απλώς επισκέπτης, όχι 401. */
    @Test
    void invalidTokenIsTreatedAsGuest() throws Exception {
        for (String url : publicUrls()) {
            mvc.perform(get(url).header("Authorization", "Bearer not-a-valid-token")).andExpect(status().isOk());
        }
        mvc.perform(get("/api/players/" + playerId).header("Authorization", "Bearer not-a-valid-token"))
                .andExpect(jsonPath("$.player.age").value((Object) null));
        mvc.perform(get("/api/me").header("Authorization", "Bearer not-a-valid-token")).andExpect(status().isUnauthorized());
    }

    @Test
    void memberAndAdminPagesNeedLogin() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me/subscription")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me/rewards")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/me/subscription/checkout")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/" + playerId + "/avatar")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/subscriptions")).andExpect(status().isUnauthorized());
    }

    /** Μόνο τα GET είναι ανοιχτά: αλλαγές χωρίς σύνδεση → 401. */
    @Test
    void writesNeedLogin() throws Exception {
        mvc.perform(post("/api/matches").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/matches/" + matchId).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/matches/" + matchId)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/announcements").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/players/" + playerId)).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/about").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
    }

    /** Επισκέπτης: χωρίς ηλικία και ημερομηνία γέννησης· μέλος: με τιμή. Και τα δύο από το ίδιο cache. */
    @Test
    void playerAgeOnlyForMembers() throws Exception {
        int age = Period.between(BIRTH, LocalDate.now()).getYears();

        mvc.perform(get("/api/players/" + playerId))
                .andExpect(jsonPath("$.player.age").value((Object) null))
                .andExpect(jsonPath("$.player.birthDate").value((Object) null))
                .andExpect(jsonPath("$.player.fullName").value("Νίκος Παπαδόπουλος"));
        mvc.perform(get("/api/players/" + playerId).header("Authorization", member))
                .andExpect(jsonPath("$.player.age").value(age))
                .andExpect(jsonPath("$.player.birthDate").value(BIRTH.toString()));
        // Ξανά ως επισκέπτης μετά το μέλος: το cache δεν «διαρρέει» την ηλικία
        mvc.perform(get("/api/players/" + playerId))
                .andExpect(jsonPath("$.player.age").value((Object) null));

        mvc.perform(get("/api/players"))
                .andExpect(jsonPath("$[0].age").value((Object) null))
                .andExpect(jsonPath("$[0].birthDate").value((Object) null));
        mvc.perform(get("/api/players").header("Authorization", member))
                .andExpect(jsonPath("$[0].age").value(age));
    }
}
