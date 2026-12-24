package gr.team.app.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;

/**
 * Cache στη μνήμη για ό,τι διαβάζουν όλοι οι χρήστες και αλλάζει μόνο ο admin: βαθμολογία, αγώνες,
 * στατιστικά, ρόστερ, ανακοινώσεις, «Σύλλογος». Τα δεδομένα είναι ίδια για όλους (όχι ανά χρήστη).
 * <p>
 * Κάθε αλλαγή του admin αδειάζει τα σχετικά caches ({@code @CacheEvict}). Το proxy κάνει το άδειασμα
 * <b>μετά το commit</b>: αλλιώς ένα ταυτόχρονο αίτημα θα μπορούσε να ξαναγεμίσει το cache με τα παλιά δεδομένα.
 * Το TTL είναι μόνο δίχτυ ασφαλείας (π.χ. για αλλαγή κατευθείαν στη βάση).
 * <p>
 * Ένας server → αρκεί cache στη μνήμη. Με πολλά αντίγραφα του backend θα χρειαζόταν κοινό cache (π.χ. Redis).
 */
@Configuration
@EnableCaching
public class CacheConfig {

    // ---------- Ονόματα caches ----------
    public static final String STANDINGS = "standings";
    public static final String MATCHES = "matches";              // λίστες αγώνων (key: view)
    public static final String MATCH_DETAILS = "matchDetails";   // key: id αγώνα
    public static final String TEAMS = "teams";
    public static final String PLAYER_STATS = "playerStats";
    public static final String STATS_OVERVIEW = "statsOverview";
    public static final String PLAYER_PROFILE = "playerProfile"; // key: id παίκτη
    public static final String ROSTER = "roster";
    public static final String ANNOUNCEMENTS = "announcements";  // key: all | latest | id
    public static final String STAFF = "staff";
    public static final String ABOUT = "about";
    public static final String ACADEMY = "academy";                  // η σελίδα «Ακαδημία»
    public static final String ACADEMY_MATCHES = "academyMatches";   // key: id τμήματος ή all

    @Bean
    CacheManager cacheManager(@Value("${app.cache.ttl-minutes:30}") long ttlMinutes,
                              @Value("${app.cache.max-entries:1000}") long maxEntries) {
        CaffeineCacheManager caffeine = new CaffeineCacheManager();
        caffeine.setCacheNames(List.of(STANDINGS, MATCHES, MATCH_DETAILS, TEAMS, PLAYER_STATS, STATS_OVERVIEW,
                PLAYER_PROFILE, ROSTER, ANNOUNCEMENTS, STAFF, ABOUT, ACADEMY, ACADEMY_MATCHES));
        caffeine.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(ttlMinutes))
                .maximumSize(maxEntries));
        caffeine.setAllowNullValues(false);
        return new TransactionAwareCacheManagerProxy(caffeine);
    }
}
