package gr.team.app.sponsor;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Οι χορηγοί: ο φάκελος (app.sponsors.dir) και η λίστα από το sponsors.yml μέσα σε αυτόν
 * (app.sponsors.items). Η λίστα είναι σε YAML και όχι σε .properties: το Spring διαβάζει τα .properties
 * ως ISO-8859-1 και τα ελληνικά ονόματα θα χαλούσαν.
 */
@ConfigurationProperties("app.sponsors")
public record SponsorProperties(String dir, List<Item> items) {

    /** Ένας χορηγός: όνομα, αρχείο λογότυπου μέσα στον φάκελο, και (προαιρετικά) σύνδεσμος https. */
    public record Item(String name, String file, String url) { }

    public SponsorProperties {
        if (dir == null || dir.isBlank()) dir = "sponsors";
        items = items == null ? List.of() : List.copyOf(items);
    }
}
