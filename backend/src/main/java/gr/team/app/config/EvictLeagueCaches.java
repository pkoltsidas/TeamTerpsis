package gr.team.app.config;

import org.springframework.cache.annotation.CacheEvict;

import java.lang.annotation.*;

import static gr.team.app.config.CacheConfig.*;

/**
 * Αδειάζει ό,τι υπολογίζεται από αγώνες, γεγονότα, συνθέσεις, ομάδες και παίκτες. Αλλάζουν μαζί:
 * π.χ. ένα σκορ αλλάζει βαθμολογία, λίστες αγώνων, στατιστικά και προφίλ παικτών.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@CacheEvict(cacheNames = {STANDINGS, MATCHES, MATCH_DETAILS, TEAMS, PLAYER_STATS, STATS_OVERVIEW, PLAYER_PROFILE},
        allEntries = true)
public @interface EvictLeagueCaches { }
