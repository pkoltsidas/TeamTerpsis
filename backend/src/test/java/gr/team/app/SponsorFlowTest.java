package gr.team.app;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Χορηγοί: ανοιχτά χωρίς σύνδεση, μόνο οι έγκυροι, και σερβίρονται μόνο τα αρχεία της λίστας. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:sponsors;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123"
})
@AutoConfigureMockMvc
class SponsorFlowTest {

    /** Λίγα bytes αρκούν: ο server δεν ανοίγει την εικόνα, μόνο τη σερβίρει. */
    static final byte[] IMAGE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F'};

    @TempDir
    static Path dir;

    @DynamicPropertySource
    static void sponsors(DynamicPropertyRegistry registry) throws IOException {
        Files.write(dir.resolve("alpha.jpg"), IMAGE);
        Files.write(dir.resolve("beta.png"), IMAGE);
        Files.write(dir.resolve("other.jpg"), IMAGE);                 // στον φάκελο αλλά όχι στη λίστα
        Files.writeString(dir.resolve("sponsors.yml"), "app: {}\n");   // δεν σερβίρεται ποτέ
        registry.add("app.sponsors.dir", dir::toString);
        registry.add("app.sponsors.items[0].name", () -> "Φούρνος Άλφα");
        registry.add("app.sponsors.items[0].file", () -> "alpha.jpg");
        registry.add("app.sponsors.items[0].url", () -> "https://alpha.example.gr");
        // Λάθος εγγραφή: σύνδεσμος χωρίς https → παραλείπεται
        registry.add("app.sponsors.items[1].name", () -> "Λάθος");
        registry.add("app.sponsors.items[1].file", () -> "other.jpg");
        registry.add("app.sponsors.items[1].url", () -> "http://insecure.example.gr");
        registry.add("app.sponsors.items[2].name", () -> "Κάβα Βήτα");
        registry.add("app.sponsors.items[2].file", () -> "beta.png");
    }

    @Autowired
    MockMvc mvc;

    @Test
    void listsValidSponsorsWithoutLogin() throws Exception {
        mvc.perform(get("/api/sponsors"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("max-age=3600")))
                .andExpect(header().string("Cache-Control", containsString("public")))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Φούρνος Άλφα"))
                .andExpect(jsonPath("$[0].logoUrl").value("/api/sponsors/files/alpha.jpg"))
                .andExpect(jsonPath("$[0].url").value("https://alpha.example.gr"))
                .andExpect(jsonPath("$[1].name").value("Κάβα Βήτα"))
                .andExpect(jsonPath("$[1].url").doesNotExist());
    }

    @Test
    void servesOnlyListedLogos() throws Exception {
        mvc.perform(get("/api/sponsors/files/alpha.jpg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(content().bytes(IMAGE))
                .andExpect(header().string("Cache-Control", containsString("max-age=86400")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mvc.perform(get("/api/sponsors/files/beta.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));

        mvc.perform(get("/api/sponsors/files/sponsors.yml")).andExpect(status().isNotFound());
        mvc.perform(get("/api/sponsors/files/other.jpg")).andExpect(status().isNotFound());
        // Κωδικοποιημένο «/»: το κόβει το firewall του Spring Security (και ο Tomcat) πριν φτάσει εδώ → 400
        mvc.perform(get("/api/sponsors/files/..%2Fsponsors.yml")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/sponsors/files/..sponsors.yml")).andExpect(status().isNotFound());
        mvc.perform(get("/api/sponsors/files/missing.jpg")).andExpect(status().isNotFound());
    }
}
