package gr.team.app;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Χωρίς φάκελο χορηγών το app ξεκινά κανονικά, απλώς χωρίς χορηγούς. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:nosponsors;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=admin@test.gr",
        "app.admin.password=AdminPass123",
        "app.jwt.secret=test-secret-test-secret-test-secret-123",
        "app.sponsors.dir=target/no-such-sponsors-dir",
        "app.sponsors.items[0].name=Κάποιος",
        "app.sponsors.items[0].file=logo.jpg"
})
@AutoConfigureMockMvc
class SponsorMissingDirTest {

    @Autowired
    MockMvc mvc;

    @Test
    void startsWithEmptyList() throws Exception {
        mvc.perform(get("/api/sponsors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/sponsors/files/logo.jpg")).andExpect(status().isNotFound());
    }
}
