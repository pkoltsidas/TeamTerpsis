package gr.team.app;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Επιβραβεύσεις: πόντοι από γκολ / ασίστ του αγαπημένου παίκτη (με τον αγαπημένο της ώρας της σέντρας),
 * πόντοι για συνδρομή στην ώρα της, εξαργύρωση που ολοκληρώνει ο admin, ακύρωση, απόρριψη, διορθώσεις.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:rewards;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123"
})
@AutoConfigureMockMvc
class RewardFlowTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    gr.team.app.repository.AppUserRepository users;

    private String admin;

    @Test
    void earnAndRedeemPoints() throws Exception {
        admin = token(post("/api/auth/login"), """
                {"email":"admin@test.gr","password":"AdminPass123"}""");
        String fan1 = token(post("/api/auth/register"), """
                {"fullName":"Φίλος Ένα","email":"fan1@test.gr","password":"password123"}""");
        String fan2 = token(post("/api/auth/register"), """
                {"fullName":"Φίλος Δύο","email":"fan2@test.gr","password":"password123"}""");

        String us = create("/api/admin/teams", """
                {"name":"Τερψιθέα","ourTeam":true}""");
        String them = create("/api/admin/teams", """
                {"name":"Αντίπαλος","ourTeam":false}""");
        String a = create("/api/admin/players", """
                {"firstName":"Άλφα","lastName":"Α","shirtNumber":9,"position":"FORWARD"}""");
        String b = create("/api/admin/players", """
                {"firstName":"Βήτα","lastName":"Β","shirtNumber":8,"position":"MIDFIELDER"}""");

        // Αρχικά: 0 πόντοι, χωρίς αγαπημένο, προεπιλεγμένοι κανόνες και τα δύο δώρα-παραδείγματα
        mvc.perform(get("/api/me/rewards").header("Authorization", fan1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(0))
                .andExpect(jsonPath("$.favorite").doesNotExist())
                .andExpect(jsonPath("$.rules.pointsPerGoal").value(10))
                .andExpect(jsonPath("$.rules.pointsPerAssist").value(5))
                .andExpect(jsonPath("$.rules.pointsPerOnTimeMonth").value(20))
                .andExpect(jsonPath("$.catalog.length()").value(2));

        // Αγαπημένοι: fan1 → Α, fan2 → Β. Άγνωστος παίκτης → 404
        favorite(fan1, a).andExpect(jsonPath("$.favorite.fullName").value("Άλφα Α"));
        favorite(fan2, b).andExpect(jsonPath("$.favorite.shirtNumber").value(8));
        favorite(fan2, "PL0000000000").andExpect(status().isNotFound());

        // Αγώνας που ξεκινά μετά τις επιλογές: γκολ Α με ασίστ Β, πέναλτι Β
        String kickoff = LocalDateTime.now(ZoneId.of("Europe/Athens")).plusHours(1).truncatedTo(ChronoUnit.MINUTES).toString();
        String match = create("/api/admin/matches", """
                {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"%s","round":1}""".formatted(us, them, kickoff));
        result(match, 2, 0);
        event(match, """
                {"type":"GOAL","minute":10,"teamId":"%s","playerId":"%s","otherPlayerId":"%s"}""".formatted(us, a, b));
        String events = event(match, """
                {"type":"PENALTY_GOAL","minute":50,"teamId":"%s","playerId":"%s"}""".formatted(us, b));
        balance(fan1, 10, 0);
        balance(fan2, 15, 0);
        mvc.perform(get("/api/me/rewards").header("Authorization", fan2))
                .andExpect(jsonPath("$.history.length()").value(2))
                .andExpect(jsonPath("$.history[?(@.reason == 'ASSIST')].points").value(5));

        // Αγώνας που ξεκίνησε πριν διαλέξουν αγαπημένο: δεν δίνει πόντους (όχι «αγαπημένος» μετά το γκολ)
        String past = create("/api/admin/matches", """
                {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"2026-01-10T15:00:00","round":2}""".formatted(us, them));
        result(past, 1, 0);
        event(past, """
                {"type":"GOAL","minute":5,"teamId":"%s","playerId":"%s"}""".formatted(us, a));
        balance(fan1, 10, 0);

        // Σβήνεται το πέναλτι: φεύγουν και οι πόντοι του
        List<String> penalty = JsonPath.read(events, "$.events[?(@.type == 'PENALTY_GOAL')].id");
        mvc.perform(delete("/api/admin/matches/" + match + "/events/" + penalty.get(0)).header("Authorization", admin))
                .andExpect(status().isOk());
        balance(fan2, 5, 0);

        // Συνδρομή: πρώτη πληρωμή (στην ώρα της) 1 μήνας = 20, μετά 2 μήνες ενώ είναι ενεργή = 40
        List<String> ids = JsonPath.read(mvc.perform(get("/api/admin/rewards").header("Authorization", admin))
                .andReturn().getResponse().getContentAsString(), "$.members[?(@.email == 'fan1@test.gr')].userId");
        String fan1Id = ids.get(0);
        manualPayment(fan1Id, 1);
        manualPayment(fan1Id, 2);
        balance(fan1, 70, 0);

        // Εξαργύρωση: το εισιτήριο θέλει 100 → δεν φτάνουν (και η σύνοψη δεν δείχνει διαθέσιμο δώρο)
        String ticket = JsonPath.read(mvc.perform(get("/api/me/rewards").header("Authorization", fan1))
                .andReturn().getResponse().getContentAsString(), "$.catalog[0].id");
        redeem(fan1, ticket).andExpect(status().isBadRequest());
        mvc.perform(get("/api/me/rewards/summary").header("Authorization", fan1))
                .andExpect(jsonPath("$.balance").value(70))
                .andExpect(jsonPath("$.affordableRewardIds.length()").value(0));

        // Ο admin προσθέτει 50 → 120. Ο απλός χρήστης δεν μπορεί
        mvc.perform(post("/api/admin/rewards/members/" + fan1Id + "/adjust").header("Authorization", fan1)
                .contentType(MediaType.APPLICATION_JSON).content("{\"points\":1000,\"note\":\"χαχα\"}"))
                .andExpect(status().isForbidden());
        adjust(fan1Id, 50);
        balance(fan1, 120, 0);
        mvc.perform(get("/api/me/rewards/summary").header("Authorization", fan1))
                .andExpect(jsonPath("$.balance").value(120))
                .andExpect(jsonPath("$.available").value(120))
                .andExpect(jsonPath("$.affordableRewardIds[0]").value(ticket));
        mvc.perform(get("/api/me/rewards/summary")).andExpect(status().isUnauthorized());

        // Αίτημα: 100 δεσμεύονται, δεύτερο ίδιο αίτημα δεν χωράει. Ακύρωση → αποδεσμεύονται
        String req = JsonPath.read(redeem(fan1, ticket).andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(20))
                .andReturn().getResponse().getContentAsString(), "$.redemptions[0].id");
        redeem(fan1, ticket).andExpect(status().isBadRequest());
        mvc.perform(post("/api/me/rewards/redemptions/" + req + "/cancel").header("Authorization", fan2))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/me/rewards/redemptions/" + req + "/cancel").header("Authorization", fan1))
                .andExpect(jsonPath("$.redemptions[0].status").value("CANCELLED"));
        balance(fan1, 120, 0);

        // Νέο αίτημα, ο admin το βλέπει στην αναμονή και το ολοκληρώνει: αφαιρούνται οι πόντοι
        req = JsonPath.read(redeem(fan1, ticket).andReturn().getResponse().getContentAsString(), "$.redemptions[0].id");
        // Δεσμευμένοι πόντοι: δεν φτάνουν για δεύτερο, άρα κανένα «διαθέσιμο δώρο»
        mvc.perform(get("/api/me/rewards/summary").header("Authorization", fan1))
                .andExpect(jsonPath("$.available").value(20))
                .andExpect(jsonPath("$.affordableRewardIds.length()").value(0));
        // Το νούμερο του admin: 1 αίτημα σε αναμονή· ο απλός χρήστης δεν το βλέπει
        mvc.perform(get("/api/admin/rewards/pending-count").header("Authorization", admin))
                .andExpect(jsonPath("$.count").value(1));
        mvc.perform(get("/api/admin/rewards/pending-count").header("Authorization", fan1))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/rewards").header("Authorization", admin))
                .andExpect(jsonPath("$.pending.length()").value(1))
                .andExpect(jsonPath("$.pending[0].userName").value("Φίλος Ένα"));
        // Χωρίς κωδικό μέλους ή με λάθος κωδικό: δεν παραδίδεται
        mvc.perform(post("/api/admin/rewards/redemptions/" + req + "/complete").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"Παραλαβή στην προπόνηση\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/rewards/redemptions/" + req + "/complete").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"memberCode\":\"1234567890\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("δεν ταιριάζει")));
        String fan1Code = JsonPath.read(mvc.perform(get("/api/me/member-code").header("Authorization", fan1))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.memberCode");
        org.junit.jupiter.api.Assertions.assertTrue(fan1Code.matches("[1-9]\\d{9}"), fan1Code);
        mvc.perform(post("/api/admin/rewards/redemptions/" + req + "/complete").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Παραλαβή στην προπόνηση\",\"memberCode\":\"" + fan1Code + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pending.length()").value(0))
                .andExpect(jsonPath("$.recent[0].status").value("COMPLETED"));
        mvc.perform(get("/api/admin/rewards/pending-count").header("Authorization", admin))
                .andExpect(jsonPath("$.count").value(0));
        balance(fan1, 20, 0);
        mvc.perform(get("/api/me/rewards").header("Authorization", fan1))
                .andExpect(jsonPath("$.history[0].reason").value("REDEMPTION"))
                .andExpect(jsonPath("$.history[0].points").value(-100))
                .andExpect(jsonPath("$.redemptions[0].adminNote").value("Παραλαβή στην προπόνηση"));
        mvc.perform(post("/api/admin/rewards/redemptions/" + req + "/complete").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"memberCode\":\"" + fan1Code + "\"}"))
                .andExpect(status().isBadRequest());

        // Απόρριψη: τίποτα δεν αφαιρείται
        adjust(fan1Id, 100);
        req = JsonPath.read(redeem(fan1, ticket).andReturn().getResponse().getContentAsString(), "$.redemptions[0].id");
        mvc.perform(post("/api/admin/rewards/redemptions/" + req + "/reject").header("Authorization", admin))
                .andExpect(status().isOk());
        balance(fan1, 120, 0);

        // Νέοι κανόνες και νέο δώρο
        mvc.perform(put("/api/admin/rewards/rules").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pointsPerGoal\":15,\"pointsPerAssist\":7,\"pointsPerOnTimeMonth\":0}"))
                .andExpect(jsonPath("$.rules.pointsPerGoal").value(15));
        mvc.perform(post("/api/admin/rewards/catalog").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Κασκόλ\",\"costPoints\":50}"))
                .andExpect(jsonPath("$.catalog[0].name").value("Κασκόλ"));
        manualPayment(fan1Id, 1); // 0 πόντοι ανά μήνα πλέον
        balance(fan1, 120, 0);

        // Σβήνεται ο αγώνας: φεύγουν οι πόντοι της ασίστ
        mvc.perform(delete("/api/admin/matches/" + match).header("Authorization", admin)).andExpect(status().isNoContent());
        balance(fan2, 0, 0);
    }

    /** Τερματοφύλακας: πόντοι για ανέπαφη εστία (αν αγωνίστηκε) και για κάθε πέναλτι που απέκρουσε. */
    @Test
    void goalkeeperPoints() throws Exception {
        admin = token(post("/api/auth/login"), """
                {"email":"admin@test.gr","password":"AdminPass123"}""");
        String fan3 = token(post("/api/auth/register"), """
                {"fullName":"Φίλος Τρία","email":"fan3@test.gr","password":"password123"}""");
        String fan4 = token(post("/api/auth/register"), """
                {"fullName":"Φίλος Τέσσερα","email":"fan4@test.gr","password":"password123"}""");
        String us = create("/api/admin/teams", """
                {"name":"Ομάδα Κ","ourTeam":true}""");
        String them = create("/api/admin/teams", """
                {"name":"Ομάδα Λ","ourTeam":false}""");
        String gk = create("/api/admin/players", """
                {"firstName":"Γκόλκιπερ","lastName":"Ένα","position":"GOALKEEPER"}""");
        String gk2 = create("/api/admin/players", """
                {"firstName":"Γκόλκιπερ","lastName":"Δύο","position":"GOALKEEPER"}""");
        String def = create("/api/admin/players", """
                {"firstName":"Αμυντικός","lastName":"Ένα","position":"DEFENDER"}""");
        favorite(fan3, gk).andExpect(status().isOk());
        favorite(fan4, gk2).andExpect(status().isOk());
        mvc.perform(get("/api/me/rewards").header("Authorization", fan3))
                .andExpect(jsonPath("$.rules.pointsPerCleanSheet").value(10))
                .andExpect(jsonPath("$.rules.pointsPerPenaltySave").value(10));

        String kickoff = LocalDateTime.now(ZoneId.of("Europe/Athens")).plusHours(1).truncatedTo(ChronoUnit.MINUTES).toString();
        String match = create("/api/admin/matches", """
                {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"%s","round":7}""".formatted(us, them, kickoff));

        // 1–0 χωρίς σύνθεση: δεν ξέρουμε ποιος έπαιξε τέρμα → τίποτα
        result(match, 1, 0);
        balance(fan3, 0, 0);

        // Σύνθεση με βασικό τον gk → ανέπαφη εστία. Ξανά αποθήκευση: δεν διπλασιάζεται
        for (int i = 0; i < 2; i++) {
            mvc.perform(put("/api/admin/matches/" + match + "/lineup").header("Authorization", admin)
                            .contentType(MediaType.APPLICATION_JSON).content("""
                                    {"starters":[{"playerId":"%s","number":1},{"playerId":"%s","number":4}],"bench":[{"playerId":"%s","number":12}]}"""
                                    .formatted(gk, def, gk2)))
                    .andExpect(status().isOk());
        }
        balance(fan3, 10, 0);
        mvc.perform(get("/api/me/rewards").header("Authorization", fan3))
                .andExpect(jsonPath("$.history[0].reason").value("CLEAN_SHEET"));

        // Απόκρουση πέναλτι: χρειάζεται τερματοφύλακα
        mvc.perform(post("/api/admin/matches/" + match + "/events").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"type":"PENALTY_SAVED","minute":30,"teamId":"%s"}""".formatted(us)))
                .andExpect(status().isBadRequest());
        String events = event(match, """
                {"type":"PENALTY_SAVED","minute":30,"teamId":"%s","playerId":"%s"}""".formatted(us, gk));
        balance(fan3, 20, 0);

        // Μπαίνει ο gk2 με αλλαγή: παίρνει κι αυτός ανέπαφη εστία
        event(match, """
                {"type":"SUBSTITUTION","minute":80,"teamId":"%s","playerId":"%s","otherPlayerId":"%s"}""".formatted(us, gk2, gk));
        balance(fan4, 10, 0);
        balance(fan3, 20, 0);

        // Διόρθωση σκορ σε 1–1: φεύγει η ανέπαφη εστία, μένει το πέναλτι
        result(match, 1, 1);
        balance(fan3, 10, 0);
        balance(fan4, 0, 0);

        // Σβήνεται η απόκρουση: φεύγουν και οι πόντοι της
        List<String> saved = JsonPath.read(events, "$.events[?(@.type == 'PENALTY_SAVED')].id");
        mvc.perform(delete("/api/admin/matches/" + match + "/events/" + saved.get(0)).header("Authorization", admin))
                .andExpect(status().isOk());
        balance(fan3, 0, 0);
    }

    // ---------- Βοηθητικά ----------

    private String token(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req, String json) throws Exception {
        return "Bearer " + JsonPath.read(mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn().getResponse().getContentAsString(), "$.token");
    }

    private String create(String url, String json) throws Exception {
        return JsonPath.read(mvc.perform(post(url).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
    }

    private void result(String match, int home, int away) throws Exception {
        mvc.perform(put("/api/admin/matches/" + match + "/result").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"homeScore\":%d,\"awayScore\":%d}".formatted(home, away)))
                .andExpect(status().isOk());
    }

    private String event(String match, String json) throws Exception {
        return mvc.perform(post("/api/admin/matches/" + match + "/events").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    }

    private ResultActions favorite(String user, String playerId) throws Exception {
        return mvc.perform(put("/api/me/rewards/favorite").header("Authorization", user)
                .contentType(MediaType.APPLICATION_JSON).content("{\"playerId\":\"" + playerId + "\"}"));
    }

    private ResultActions redeem(String user, String rewardId) throws Exception {
        return mvc.perform(post("/api/me/rewards/redeem").header("Authorization", user)
                .contentType(MediaType.APPLICATION_JSON).content("{\"rewardId\":\"" + rewardId + "\"}"));
    }

    private void adjust(String userId, int points) throws Exception {
        mvc.perform(post("/api/admin/rewards/members/" + userId + "/adjust").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"points\":%d,\"note\":\"Δώρο εθελοντή\"}".formatted(points)))
                .andExpect(status().isOk());
    }

    private void manualPayment(String userId, int months) throws Exception {
        mvc.perform(post("/api/admin/subscriptions/" + userId + "/manual").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"months\":%d,\"memberCode\":\"%s\"}"
                                .formatted(months, users.findById(userId).orElseThrow().getMemberCode())))
                .andExpect(status().isOk());
    }

    private void balance(String user, int balance, int reserved) throws Exception {
        mvc.perform(get("/api/me/rewards").header("Authorization", user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(balance))
                .andExpect(jsonPath("$.reserved").value(reserved))
                .andExpect(jsonPath("$.available").value(balance - reserved));
    }
}
