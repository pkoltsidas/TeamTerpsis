package gr.team.app;

import com.jayway.jsonpath.JsonPath;
import gr.team.app.config.CacheConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Cache στον server (αδειάζει με κάθε αλλαγή του admin) και ETag / 304 στον browser. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:caching;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123"
})
@AutoConfigureMockMvc
class CachingFlowTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    CacheManager caches;

    @Test
    void cachedDataIsRefreshedAfterAdminChangesAndEtagGives304() throws Exception {
        String admin = "Bearer " + JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@test.gr","password":"AdminPass123"}"""))
                .andReturn().getResponse().getContentAsString(), "$.token");

        String us = JsonPath.read(mvc.perform(post("/api/admin/teams").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Εμείς","ourTeam":true}""")).andReturn().getResponse().getContentAsString(), "$.id");
        String them = JsonPath.read(mvc.perform(post("/api/admin/teams").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Αυτοί","ourTeam":false}""")).andReturn().getResponse().getContentAsString(), "$.id");
        String match = JsonPath.read(mvc.perform(post("/api/admin/matches").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"homeTeamId":"%s","awayTeamId":"%s","kickoff":"2026-12-14T15:00:00","venue":"Γήπεδο","round":1}"""
                        .formatted(us, them))).andReturn().getResponse().getContentAsString(), "$.id");

        // 1η ανάγνωση: γεμίζει το cache, η απάντηση έχει ETag και «private, no-cache»
        String etag = mvc.perform(get("/api/standings").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].points").value(0))
                .andExpect(header().string("Cache-Control", "private, no-cache"))
                .andExpect(header().exists("ETag"))
                .andReturn().getResponse().getHeader("ETag");
        assertThat(caches.getCache(CacheConfig.STANDINGS).get(org.springframework.cache.interceptor.SimpleKey.EMPTY))
                .isNotNull();

        // Ίδια δεδομένα → 304 χωρίς σώμα
        mvc.perform(get("/api/standings").header("Authorization", admin).header("If-None-Match", etag))
                .andExpect(status().isNotModified());

        // Ο admin περνάει σκορ → το cache αδειάζει, η βαθμολογία αλλάζει αμέσως, νέο ETag
        mvc.perform(put("/api/admin/matches/" + match + "/result").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"homeScore":2,"awayScore":0}"""))
                .andExpect(status().isOk());
        mvc.perform(get("/api/standings").header("Authorization", admin).header("If-None-Match", etag))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].teamName").value("Εμείς"))
                .andExpect(jsonPath("$[0].points").value(3));
        mvc.perform(get("/api/home").header("Authorization", admin))
                .andExpect(jsonPath("$.ourStanding.points").value(3))
                .andExpect(jsonPath("$.lastResult.homeScore").value(2));

        // Ανακοινώσεις: νέα ανακοίνωση φαίνεται αμέσως παρά το cache
        mvc.perform(get("/api/announcements").header("Authorization", admin)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(post("/api/admin/announcements").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"title":"Νέα","body":"Κείμενο","pinned":false}""")).andExpect(status().isCreated());
        mvc.perform(get("/api/announcements").header("Authorization", admin)).andExpect(jsonPath("$.length()").value(1));

        // Προσωπικά δεδομένα: όχι στον δίσκο του browser
        mvc.perform(get("/api/me").header("Authorization", admin))
                .andExpect(header().string("Cache-Control", containsString("no-store")));
    }
}
