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

/** Οι ομάδες ενός αγώνα δεν αλλάζουν όταν έχει γεγονότα ή σύνθεση· τα υπόλοιπα στοιχεία αλλάζουν κανονικά. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:matchteamslock;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123"
})
@AutoConfigureMockMvc
class MatchTeamsLockTest {

    private static final String MATCH = """
            {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"%s","venue":"Δημοτικό","round":3}""";

    @Autowired
    MockMvc mvc;

    @Test
    void teamsLockOnceTheMatchHasEvents() throws Exception {
        String admin = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@test.gr","password":"AdminPass123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");
        String us = team(admin, "Εμείς", true);
        String them = team(admin, "Αντίπαλος Α", false);
        String other = team(admin, "Αντίπαλος Β", false);
        String match = JsonPath.read(mvc.perform(post("/api/admin/matches").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(MATCH.formatted(us, them, "2026-12-14T15:00:00")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");

        // Χωρίς γεγονότα: η φιλοξενούμενη αλλάζει
        mvc.perform(put("/api/admin/matches/" + match).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(MATCH.formatted(us, other, "2026-12-14T15:00:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.awayTeam.id").value(other));

        // Σκορ 0-1 και το γκολ του αντιπάλου: οι ομάδες κλειδώνουν
        mvc.perform(put("/api/admin/matches/" + match + "/result").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"homeScore\":0,\"awayScore\":1}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/admin/matches/" + match + "/events").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"GOAL","minute":12,"teamId":"%s","playerName":"Παπαδόπουλος"}""".formatted(other)))
                .andExpect(status().isCreated());
        mvc.perform(put("/api/admin/matches/" + match).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(MATCH.formatted(us, them, "2026-12-14T15:00:00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ο αγώνας έχει ήδη γεγονότα ή σύνθεση: σβήσε τα πρώτα για να αλλάξεις ομάδες."));
        mvc.perform(put("/api/admin/matches/" + match).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(MATCH.formatted(other, us, "2026-12-14T15:00:00")))
                .andExpect(status().isConflict());

        // Η ώρα αλλάζει κανονικά, ακόμα και με γεγονότα
        mvc.perform(put("/api/admin/matches/" + match).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(MATCH.formatted(us, other, "2026-12-14T18:30:00")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.awayTeam.id").value(other))
                .andExpect(jsonPath("$.kickoff").value("2026-12-14T18:30:00"));
    }

    private String team(String admin, String name, boolean ours) throws Exception {
        return JsonPath.read(mvc.perform(post("/api/admin/teams").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"ourTeam\":" + ours + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }
}
