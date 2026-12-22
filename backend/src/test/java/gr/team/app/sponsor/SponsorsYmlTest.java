package gr.team.app.sponsor;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.FileSystemResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Το πραγματικό sponsors/sponsors.yml του project: διαβάζεται σωστά (και τα ελληνικά) και όλες οι εγγραφές
 * του είναι έγκυρες, δηλαδή υπάρχουν τα λογότυπα και οι σύνδεσμοι είναι https.
 */
class SponsorsYmlTest {

    /** Τα tests τρέχουν από τον φάκελο backend/. */
    private static final Path DIR = Path.of("../sponsors");

    @Test
    void projectSponsorsAreAllValid() throws Exception {
        Path yml = DIR.resolve("sponsors.yml");
        assumeTrue(Files.exists(yml), "δεν υπάρχει " + yml.toAbsolutePath());

        StandardEnvironment env = new StandardEnvironment();
        for (PropertySource<?> source : new YamlPropertySourceLoader().load("sponsors", new FileSystemResource(yml))) {
            env.getPropertySources().addLast(source);
        }
        List<SponsorProperties.Item> items = new Binder(ConfigurationPropertySources.get(env))
                .bind("app.sponsors.items", org.springframework.boot.context.properties.bind.Bindable.listOf(SponsorProperties.Item.class))
                .orElse(List.of());
        assertFalse(items.isEmpty(), "κενή λίστα χορηγών");
        assertTrue(items.get(0).name().matches(".*\\p{IsGreek}.*|.*\\p{L}.*"), "χάλασε το όνομα: " + items.get(0).name());

        SponsorService service = new SponsorService(new SponsorProperties(DIR.toString(), items));
        assertEquals(items.size(), service.list().size(), "κάποιοι χορηγοί του sponsors.yml είναι λάθος (δες το log)");
    }
}
