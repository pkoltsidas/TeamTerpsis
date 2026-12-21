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

/**
 * Στατιστικά από έναν αγώνα:
 *  A, B βασικοί, C στον πάγκο.
 *  10' γκολ A (ασίστ B) · 30' κίτρινη B · 60' αλλαγή C↔B · 80' γκολ C · 85' κόκκινη A
 *  → A: 85', 1 γκολ, 1 κόκκινη · B: 60', 1 ασίστ, 1 κίτρινη · C: 30', 1 γκολ
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:stats;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123"
})
@AutoConfigureMockMvc
class PlayerStatsFlowTest {

    @Autowired
    MockMvc mvc;

    private String admin;

    @Test
    void statsFromLineupAndEvents() throws Exception {
        admin = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@test.gr","password":"AdminPass123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");

        String us = create("/api/admin/teams", """
                {"name":"Τερψιθέα","ourTeam":true}""");
        String them = create("/api/admin/teams", """
                {"name":"Αντίπαλος","ourTeam":false}""");
        String other = create("/api/admin/teams", """
                {"name":"Τρίτη ομάδα","ourTeam":false}""");
        String a = create("/api/admin/players", """
                {"firstName":"Άλφα","lastName":"Α","shirtNumber":9,"position":"FORWARD","birthDate":"2000-05-01","bio":"Σέντερ φορ."}""");
        String b = create("/api/admin/players", """
                {"firstName":"Βήτα","lastName":"Β","shirtNumber":8,"position":"MIDFIELDER"}""");
        String c = create("/api/admin/players", """
                {"firstName":"Γάμμα","lastName":"Γ","shirtNumber":14,"position":"FORWARD"}""");

        String match = create("/api/admin/matches", """
                {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"2026-11-01T15:00:00","round":1}""".formatted(us, them));
        // Αγώνας άλλων ομάδων, ακόμα αδιάθετος: φαίνεται μόνο στον όμιλο
        create("/api/admin/matches", """
                {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"2026-12-20T15:00:00","round":2}""".formatted(them, other));

        mvc.perform(put("/api/admin/matches/" + match + "/result").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"homeScore":2,"awayScore":0}""")).andExpect(status().isOk());
        mvc.perform(put("/api/admin/matches/" + match + "/lineup").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"starters":[{"playerId":"%s","number":9},{"playerId":"%s","number":7}],"bench":[{"playerId":"%s","number":14}]}"""
                        .formatted(a, b, c))).andExpect(status().isOk());
        event(match, """
                {"type":"GOAL","minute":10,"teamId":"%s","playerId":"%s","otherPlayerId":"%s"}""".formatted(us, a, b));
        event(match, """
                {"type":"YELLOW_CARD","minute":30,"teamId":"%s","playerId":"%s"}""".formatted(us, b));
        event(match, """
                {"type":"SUBSTITUTION","minute":60,"teamId":"%s","playerId":"%s","otherPlayerId":"%s"}""".formatted(us, c, b));
        event(match, """
                {"type":"GOAL","minute":80,"teamId":"%s","playerId":"%s"}""".formatted(us, c));
        event(match, """
                {"type":"RED_CARD","minute":85,"teamId":"%s","playerId":"%s"}""".formatted(us, a));

        // Πίνακας στατιστικών (ταξινόμηση: γκολ, ασίστ, λεπτά)
        mvc.perform(get("/api/players/stats").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].fullName").value("Άλφα Α"))
                .andExpect(jsonPath("$[0].minutes").value(85))
                .andExpect(jsonPath("$[0].goals").value(1))
                .andExpect(jsonPath("$[0].redCards").value(1))
                .andExpect(jsonPath("$[0].starts").value(1))
                .andExpect(jsonPath("$[1].fullName").value("Γάμμα Γ"))
                .andExpect(jsonPath("$[1].minutes").value(30))
                .andExpect(jsonPath("$[1].starts").value(0))
                .andExpect(jsonPath("$[1].appearances").value(1))
                .andExpect(jsonPath("$[2].fullName").value("Βήτα Β"))
                .andExpect(jsonPath("$[2].minutes").value(60))
                .andExpect(jsonPath("$[2].assists").value(1))
                .andExpect(jsonPath("$[2].yellowCards").value(1));

        // Σελίδα παίκτη
        mvc.perform(get("/api/players/" + a).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.player.bio").value("Σέντερ φορ."))
                .andExpect(jsonPath("$.player.age").isNumber())
                .andExpect(jsonPath("$.totals.goals").value(1))
                .andExpect(jsonPath("$.matches.length()").value(1))
                .andExpect(jsonPath("$.matches[0].match.id").value(match))
                .andExpect(jsonPath("$.matches[0].minutes").value(85));

        // Αγώνες: η ομάδα μας vs όμιλος
        mvc.perform(get("/api/matches?view=upcoming").header("Authorization", admin))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/matches?view=league-upcoming").header("Authorization", admin))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].homeTeam.name").value("Αντίπαλος"));
        mvc.perform(get("/api/matches?view=league-results").header("Authorization", admin))
                .andExpect(jsonPath("$.length()").value(1));

        // Αγώνας ΧΩΡΙΣ σύνθεση: 20' γκολ B · 70' αλλαγή C↔A
        // → A ξεκίνησε (βγήκε με αλλαγή) 70' · B ξεκίνησε (έβαλε γκολ) 90' · C μπήκε 20'
        String match2 = create("/api/admin/matches", """
                {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"2026-11-08T15:00:00","round":3}""".formatted(them, us));
        mvc.perform(put("/api/admin/matches/" + match2 + "/result").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"homeScore":0,"awayScore":1}""")).andExpect(status().isOk());
        event(match2, """
                {"type":"GOAL","minute":20,"teamId":"%s","playerId":"%s"}""".formatted(us, b));
        event(match2, """
                {"type":"SUBSTITUTION","minute":70,"teamId":"%s","playerId":"%s","otherPlayerId":"%s"}""".formatted(us, c, a));

        mvc.perform(get("/api/players/" + a).header("Authorization", admin))
                .andExpect(jsonPath("$.matches[0].match.id").value(match2))
                .andExpect(jsonPath("$.matches[0].started").value(true))
                .andExpect(jsonPath("$.matches[0].minutes").value(70))
                .andExpect(jsonPath("$.totals.minutes").value(85 + 70));
        mvc.perform(get("/api/players/" + b).header("Authorization", admin))
                .andExpect(jsonPath("$.matches[0].minutes").value(90))
                .andExpect(jsonPath("$.totals.minutes").value(60 + 90));
        mvc.perform(get("/api/players/" + c).header("Authorization", admin))
                .andExpect(jsonPath("$.matches[0].started").value(false))
                .andExpect(jsonPath("$.matches[0].minutes").value(20))
                .andExpect(jsonPath("$.totals.minutes").value(30 + 20))
                .andExpect(jsonPath("$.totals.appearances").value(2))
                .andExpect(jsonPath("$.totals.starts").value(0));

        // Σύνοψη: 2 αγώνες (180'), 3-0 γκολ · Α' ημίχρονο 10', 20' · Β' ημίχρονο 80'
        mvc.perform(get("/api/players/stats/overview").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.team.matches").value(2))
                .andExpect(jsonPath("$.team.minutesPlayed").value(180))
                .andExpect(jsonPath("$.team.goalsFor").value(3))
                .andExpect(jsonPath("$.team.goalsAgainst").value(0))
                .andExpect(jsonPath("$.team.minutesPerGoal").value(60))
                .andExpect(jsonPath("$.team.minutesPerGoalConceded").doesNotExist())
                .andExpect(jsonPath("$.team.goalsForFirstHalf").value(2))
                .andExpect(jsonPath("$.team.goalsForSecondHalf").value(1))
                .andExpect(jsonPath("$.team.goalsAgainstFirstHalf").value(0))
                // λεπτά: A 155, B 150, C 50
                .andExpect(jsonPath("$.leaders.minutes.length()").value(3))
                .andExpect(jsonPath("$.leaders.minutes[0].fullName").value("Άλφα Α"))
                .andExpect(jsonPath("$.leaders.minutes[2].fullName").value("Γάμμα Γ"))
                // γκολ: όλοι από 1, πρώτος όποιος σκόραρε σε λιγότερα λεπτά
                .andExpect(jsonPath("$.leaders.goals.length()").value(3))
                .andExpect(jsonPath("$.leaders.goals[0].fullName").value("Γάμμα Γ"))
                // κάρτες: A (κόκκινη) πριν από B (κίτρινη), ο C δεν έχει
                .andExpect(jsonPath("$.leaders.cards.length()").value(2))
                .andExpect(jsonPath("$.leaders.cards[0].fullName").value("Άλφα Α"))
                .andExpect(jsonPath("$.leaders.cards[1].fullName").value("Βήτα Β"));

        // Αγώνας χωρίς αγωνιστική, ομάδα ή ημερομηνία: 400
        for (String bad : new String[]{
                """
                {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"2026-12-01T15:00:00"}""".formatted(us, them),
                """
                {"homeTeamId":"%s","awayTeamId":"","kickoff":"2026-12-01T15:00:00","round":3}""".formatted(us),
                """
                {"homeTeamId":"%s","awayTeamId":"%s","round":3}""".formatted(us, them)}) {
            mvc.perform(post("/api/admin/matches").header("Authorization", admin)
                    .contentType(MediaType.APPLICATION_JSON).content(bad))
                    .andExpect(status().isBadRequest());
        }
    }

    private String create(String url, String json) throws Exception {
        return JsonPath.read(mvc.perform(post(url).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private void event(String match, String json) throws Exception {
        mvc.perform(post("/api/admin/matches/" + match + "/events").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isCreated());
    }
}
