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

/** Ολόκληρη η ροή: εγγραφή, σύνδεση admin, ομάδες, αγώνας, αποτέλεσμα, βαθμολογία. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:apiflow;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123",
        "server.servlet.encoding.force-response=true"
})
@AutoConfigureMockMvc
class ApiFlowTest {

    @Autowired
    MockMvc mvc;

    @Test
    void fullFlow() throws Exception {
        // Χωρίς σύνδεση: η βαθμολογία είναι δημόσια, ο λογαριασμός όχι (401)
        mvc.perform(get("/api/standings")).andExpect(status().isOk());
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());

        // Εγγραφή απλού χρήστη: μπαίνει αμέσως
        String userToken = token(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Μαρία Κ.","email":"maria@test.gr","password":"password123"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andReturn().getResponse().getContentAsString());

        // Ίδιο email δεύτερη φορά: 409
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Άλλος","email":"MARIA@test.gr","password":"password123"}"""))
                .andExpect(status().isConflict());

        // Λάθος κωδικός: 401
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"maria@test.gr","password":"wrong-password"}"""))
                .andExpect(status().isUnauthorized());

        // Ο απλός χρήστης δεν μπαίνει στο admin: 403
        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // Σύνδεση admin (φτιάχτηκε από το AdminSeeder)
        String adminToken = token(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@test.gr","password":"AdminPass123"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andReturn().getResponse().getContentAsString());
        String admin = "Bearer " + adminToken;

        String us = id(mvc.perform(post("/api/admin/teams").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Εμείς","ourTeam":true}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String them = id(mvc.perform(post("/api/admin/teams").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ομάδα Β","ourTeam":false}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());

        // Τα ids: αρχικά πίνακα + 10 τυχαία ψηφία
        for (String id : new String[]{us, them}) {
            if (!id.matches("TM\\d{10}")) throw new AssertionError("Λάθος μορφή id ομάδας: " + id);
        }
        if (us.equals(them)) throw new AssertionError("Ίδιο id σε δύο ομάδες");

        String match = id(mvc.perform(post("/api/admin/matches").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"2026-12-14T15:00:00","venue":"Δημοτικό","round":9}"""
                                .formatted(us, them)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());

        // Ο χρήστης βλέπει τον αγώνα στους επόμενους
        mvc.perform(get("/api/matches").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].awayTeam.name").value("Ομάδα Β"));

        // Ο admin περνάει σκορ
        mvc.perform(put("/api/admin/matches/" + match + "/result").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"homeScore":2,"awayScore":1}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINISHED"))
                .andExpect(jsonPath("$.outcome").value("WIN"));

        // Η βαθμολογία ενημερώθηκε μόνη της
        mvc.perform(get("/api/standings").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].teamName").value("Εμείς"))
                .andExpect(jsonPath("$[0].points").value(3))
                .andExpect(jsonPath("$[1].points").value(0));

        // Λεπτομέρειες αγώνα: σύνθεση, γκολ, αλλαγή
        String gk = id(mvc.perform(post("/api/admin/players").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Νίκος","lastName":"Π.","shirtNumber":1,"position":"GOALKEEPER"}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String fw = id(mvc.perform(post("/api/admin/players").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Γιώργος","lastName":"Κ.","shirtNumber":9,"position":"FORWARD"}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String sub = id(mvc.perform(post("/api/admin/players").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Άρης","lastName":"Μ.","shirtNumber":14,"position":"FORWARD"}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());

        // Σύνθεση: ίδιο νούμερο σε δύο παίκτες → 400 · νούμερο εκτός 1–20 → 400
        mvc.perform(put("/api/admin/matches/" + match + "/lineup").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"starters":[{"playerId":"%s","number":9},{"playerId":"%s","number":9}],"bench":[]}""".formatted(fw, gk)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Το νούμερο 9")));
        mvc.perform(put("/api/admin/matches/" + match + "/lineup").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"starters":[{"playerId":"%s","number":21}],"bench":[]}""".formatted(fw)))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/matches/" + match + "/lineup").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"starters":[{"playerId":"%s","number":9},{"playerId":"%s","number":1}],"bench":[{"playerId":"%s","number":20}]}"""
                                .formatted(fw, gk, sub)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.starters[0].fullName").value("Νίκος Π."))   // τερματοφύλακας πρώτος
                .andExpect(jsonPath("$.starters[0].number").value(1))
                .andExpect(jsonPath("$.bench[0].number").value(20))              // νούμερο αγώνα
                .andExpect(jsonPath("$.bench[0].shirtNumber").value(14));        // νούμερο ρόστερ

        // Αγωνιστικές για την καταχώριση αποτελεσμάτων
        mvc.perform(get("/api/admin/rounds").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].round").value(9))
                .andExpect(jsonPath("$[0].total").value(1))
                .andExpect(jsonPath("$[0].finished").value(1))
                .andExpect(jsonPath("$[0].matches[0].id").value(match));
        mvc.perform(get("/api/admin/rounds").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/rounds/summary").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].round").value(9))
                .andExpect(jsonPath("$[0].total").value(1))
                .andExpect(jsonPath("$[0].finished").value(1))
                .andExpect(jsonPath("$[0].matches").doesNotExist());
        mvc.perform(get("/api/admin/rounds/9").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.round").value(9))
                .andExpect(jsonPath("$.matches[0].id").value(match));
        mvc.perform(get("/api/admin/rounds/30").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.matches.length()").value(0));

        // Αγώνας χωρίς τη δική μας ομάδα: ούτε γεγονότα ούτε σύνθεση
        String third = id(mvc.perform(post("/api/admin/teams").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ομάδα Γ","ourTeam":false}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        // Μία αγωνιστική: κάθε ομάδα μία φορά και το πολύ (ομάδες / 2) αγώνες
        mvc.perform(post("/api/admin/matches").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"2026-12-14T17:00:00","round":9}""".formatted(them, third)))
                .andExpect(status().isConflict());
        String other = id(mvc.perform(post("/api/admin/matches").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"2026-12-14T17:00:00","round":10}""".formatted(them, third)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        // 3 ομάδες, 1 αγώνας: η αγωνιστική γέμισε και η ομάδα που περισσεύει έχει ρεπό
        mvc.perform(get("/api/admin/rounds/10").header("Authorization", admin))
                .andExpect(jsonPath("$.maxMatches").value(1))
                .andExpect(jsonPath("$.bye.id").value(us));
        mvc.perform(post("/api/admin/matches").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"2026-12-14T17:00:00","round":10}""".formatted(us, third)))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/admin/matches/" + other + "/events").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"GOAL","minute":5,"teamId":"%s","playerName":"Κάποιος"}""".formatted(them)))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/matches/" + other + "/lineup").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"starters":[],"bench":[]}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/admin/matches/" + other).header("Authorization", admin))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/teams/" + third).header("Authorization", admin))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/admin/matches/" + match + "/events").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"GOAL","minute":67,"teamId":"%s","playerId":"%s"}""".formatted(us, fw)))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/admin/matches/" + match + "/events").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"GOAL","minute":12,"teamId":"%s","playerName":"Παπαδόπουλος"}""".formatted(them)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.events[0].minute").value(12))             // ταξινομημένα κατά λεπτό
                .andExpect(jsonPath("$.events[0].homeTeam").value(false))
                .andExpect(jsonPath("$.events[1].id").value(org.hamcrest.Matchers.matchesPattern("EV\\d{10}")));
        // Αλλαγή χωρίς παίκτη που βγαίνει: 400
        mvc.perform(post("/api/admin/matches/" + match + "/events").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"SUBSTITUTION","minute":70,"teamId":"%s","playerId":"%s"}""".formatted(us, sub)))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/matches/" + match + "/events").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"SUBSTITUTION","minute":70,"teamId":"%s","playerId":"%s","otherPlayerId":"%s"}"""
                                .formatted(us, sub, fw)))
                .andExpect(status().isCreated());

        // Ο χρήστης βλέπει τις λεπτομέρειες
        mvc.perform(get("/api/matches/" + match).header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.match.homeScore").value(2))
                .andExpect(jsonPath("$.events.length()").value(3))
                .andExpect(jsonPath("$.events[1].playerName").value("Γιώργος Κ."))
                .andExpect(jsonPath("$.events[2].type").value("SUBSTITUTION"))
                .andExpect(jsonPath("$.events[2].otherPlayerName").value("Γιώργος Κ."))
                .andExpect(jsonPath("$.starters.length()").value(2));

        // Γκολ πέρα από το σκορ (2–1, ο αντίπαλος έχει ήδη το 1 γκολ του): 400 με το σκορ στο μήνυμα
        mvc.perform(post("/api/admin/matches/" + match + "/events").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"GOAL","minute":80,"teamId":"%s","playerName":"Κάποιος"}""".formatted(them)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Το σκορ του αγώνα ήταν Εμείς 2 – 1 Ομάδα Β")));
        // Επεξεργασία γεγονότος: το ίδιο γκολ δεν μετράει διπλά στον έλεγχο του σκορ, κρατάει το id του
        String theirGoal = JsonPath.read(mvc.perform(get("/api/matches/" + match).header("Authorization", admin))
                .andReturn().getResponse().getContentAsString(), "$.events[0].id");
        mvc.perform(put("/api/admin/matches/" + match + "/events/" + theirGoal).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"PENALTY_GOAL","minute":85,"teamId":"%s","playerName":"Νικολάου"}""".formatted(them)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.events.length()").value(3))
                .andExpect(jsonPath("$.events[2].id").value(theirGoal))          // ξαναταξινομήθηκε κατά λεπτό
                .andExpect(jsonPath("$.events[2].type").value("PENALTY_GOAL"))
                .andExpect(jsonPath("$.events[2].playerName").value("Νικολάου"));
        // Κάρτα χωρίς παίκτη: 400 · άγνωστο γεγονός: 404
        mvc.perform(put("/api/admin/matches/" + match + "/events/" + theirGoal).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"YELLOW_CARD","minute":85,"teamId":"%s"}""".formatted(them)))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/matches/" + match + "/events/EV0000000000").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"GOAL","minute":12,"teamId":"%s","playerName":"Παπαδόπουλος"}""".formatted(them)))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/admin/matches/" + match + "/events/" + theirGoal).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"GOAL","minute":12,"teamId":"%s","playerName":"Παπαδόπουλος"}""".formatted(them)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.events[0].id").value(theirGoal));
        // Διόρθωση σκορ κάτω από τα καταχωρισμένα γκολ: 400 · σε 3–1: ΟΚ, και ξανά πίσω σε 2–1
        mvc.perform(put("/api/admin/matches/" + match + "/result").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"homeScore":2,"awayScore":0}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/matches/" + match + "/result").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"homeScore":3,"awayScore":1}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.homeScore").value(3));
        mvc.perform(put("/api/admin/matches/" + match + "/result").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"homeScore":2,"awayScore":1}"""))
                .andExpect(status().isOk());

        // Παίκτης με συμμετοχή δεν σβήνεται: 409
        mvc.perform(delete("/api/admin/players/" + fw).header("Authorization", admin))
                .andExpect(status().isConflict());

        // Ανακοίνωση από τον admin, ο χρήστης τη βλέπει στην αρχική
        mvc.perform(post("/api/admin/announcements").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Αλλαγή ώρας προπόνησης","body":"Την Πέμπτη στις 19:30.","pinned":true}"""))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/home").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastResult.outcome").value("WIN"))
                .andExpect(jsonPath("$.ourStanding.position").value(1))
                .andExpect(jsonPath("$.latestAnnouncements[0].title").value("Αλλαγή ώρας προπόνησης"));
    }

    private static String token(String json) {
        return JsonPath.read(json, "$.token");
    }

    private static String id(String json) {
        return JsonPath.read(json, "$.id");
    }
}
