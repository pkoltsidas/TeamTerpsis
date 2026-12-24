package gr.team.app.config;

import org.springframework.cache.annotation.CacheEvict;

import java.lang.annotation.*;

import static gr.team.app.config.CacheConfig.ACADEMY;
import static gr.team.app.config.CacheConfig.ACADEMY_MATCHES;

/** Αδειάζει τη σελίδα «Ακαδημία» και τις λίστες αγώνων της· σε κάθε αλλαγή του admin στην ακαδημία. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@CacheEvict(cacheNames = {ACADEMY, ACADEMY_MATCHES}, allEntries = true)
public @interface EvictAcademyCaches { }
