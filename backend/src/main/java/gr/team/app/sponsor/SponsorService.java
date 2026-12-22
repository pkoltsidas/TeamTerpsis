package gr.team.app.sponsor;

import gr.team.app.exception.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Οι χορηγοί του footer. Η λίστα και τα λογότυπα είναι σε φάκελο έξω από το build (app.sponsors.dir),
 * οπότε αλλάζουν με ένα restart του backend.
 * <p>
 * Στην εκκίνηση ελέγχεται κάθε εγγραφή· ό,τι δεν είναι σωστό γράφεται στο log και παραλείπεται, χωρίς να
 * σταματήσει το app. Σερβίρονται <b>μόνο</b> τα αρχεία της λίστας, ποτέ οτιδήποτε άλλο του φακέλου
 * (π.χ. το ίδιο το sponsors.yml).
 */
@Service
@EnableConfigurationProperties(SponsorProperties.class)
public class SponsorService {

    private static final Logger log = LoggerFactory.getLogger(SponsorService.class);

    /** Μόνο εικόνες που ο browser δείχνει με ασφάλεια (όχι svg: μπορεί να περιέχει script). */
    private static final Map<String, MediaType> TYPES = Map.of(
            "jpg", MediaType.IMAGE_JPEG,
            "jpeg", MediaType.IMAGE_JPEG,
            "png", MediaType.IMAGE_PNG,
            "webp", MediaType.parseMediaType("image/webp"));

    /** Ένας έγκυρος χορηγός· url: null αν δεν έχει σύνδεσμο. */
    public record Sponsor(String name, String file, String url, Path path, MediaType type) { }

    private final List<Sponsor> sponsors;
    private final Map<String, Sponsor> byFile;

    public SponsorService(SponsorProperties props) {
        Path dir = Path.of(props.dir()).toAbsolutePath().normalize();
        List<Sponsor> valid = new ArrayList<>();
        if (!Files.isDirectory(dir)) {
            log.warn("Χορηγοί: ο φάκελος {} δεν υπάρχει (app.sponsors.dir / SPONSORS_DIR)· το footer δεν θα έχει χορηγούς", dir);
        } else {
            for (SponsorProperties.Item item : props.items()) {
                String problem = problem(item, dir);
                if (problem != null) {
                    log.warn("Χορηγοί: παραλείπεται ο «{}» ({}): {}", item.name(), item.file(), problem);
                    continue;
                }
                String url = item.url() == null || item.url().isBlank() ? null : item.url().trim();
                valid.add(new Sponsor(item.name().trim(), item.file(), url, dir.resolve(item.file()), TYPES.get(extension(item.file()))));
            }
            log.info("Χορηγοί: {} από {}", valid.size(), dir);
        }
        this.sponsors = List.copyOf(valid);
        Map<String, Sponsor> map = new LinkedHashMap<>();
        for (Sponsor s : sponsors) map.putIfAbsent(s.file(), s);
        this.byFile = map;
    }

    /** Οι έγκυροι χορηγοί, με τη σειρά του sponsors.yml. */
    public List<Sponsor> list() {
        return sponsors;
    }

    /** Το λογότυπο ενός χορηγού της λίστας· οτιδήποτε άλλο → 404. */
    public Sponsor file(String name) {
        Sponsor s = byFile.get(name);
        if (s == null || !Files.isRegularFile(s.path())) throw new NotFoundException("Το αρχείο δεν βρέθηκε");
        return s;
    }

    public Resource resource(Sponsor s) {
        return new FileSystemResource(s.path());
    }

    /** null αν η εγγραφή είναι σωστή, αλλιώς ο λόγος (για το log). */
    private static String problem(SponsorProperties.Item item, Path dir) {
        if (item.name() == null || item.name().isBlank()) return "λείπει το όνομα";
        String file = item.file();
        if (file == null || file.isBlank()) return "λείπει το αρχείο";
        if (file.contains("/") || file.contains("\\") || file.contains("..")) return "το αρχείο πρέπει να είναι απλό όνομα, χωρίς φακέλους";
        if (!TYPES.containsKey(extension(file))) return "επιτρέπονται μόνο jpg, jpeg, png, webp";
        Path path = dir.resolve(file).normalize();
        if (!path.getParent().equals(dir) || !Files.isRegularFile(path)) return "το αρχείο δεν υπάρχει στον φάκελο";
        String url = item.url();
        if (url != null && !url.isBlank() && !url.trim().startsWith("https://")) return "ο σύνδεσμος πρέπει να ξεκινά με https://";
        return null;
    }

    private static String extension(String file) {
        int dot = file.lastIndexOf('.');
        return dot < 0 ? "" : file.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
