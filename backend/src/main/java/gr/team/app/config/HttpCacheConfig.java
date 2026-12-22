package gr.team.app.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.filter.ShallowEtagHeaderFilter;

import java.io.IOException;

/**
 * HTTP caching για τα GET του API με ETag: ο browser κρατάει την απάντηση και την επόμενη φορά ρωτάει
 * «άλλαξε;» (If-None-Match). Αν όχι, παίρνει 304 χωρίς σώμα: λιγότερα δεδομένα στο κινητό.
 * <p>
 * {@code private, no-cache}: μόνο ο browser του χρήστη την κρατάει (όχι proxies) και πάντα ελέγχει
 * με τον server πριν τη δείξει, οπότε δεν βλέπει ποτέ παλιά δεδομένα.
 * Εξαιρούνται τα προσωπικά/διαχειριστικά ({@code /api/me}, {@code /api/admin}, {@code /api/auth}): εκεί
 * μένει το {@code no-store} του Spring Security, ώστε να μη μένουν στον δίσκο μιας κοινόχρηστης συσκευής.
 */
@Configuration
public class HttpCacheConfig {

    /** Πριν από το Spring Security (-100), ώστε να «τυλίγει» την τελική απάντηση. */
    private static final int ORDER = -110;

    @Bean
    FilterRegistrationBean<ShallowEtagHeaderFilter> etagFilter() {
        FilterRegistrationBean<ShallowEtagHeaderFilter> reg = new FilterRegistrationBean<>(new ShallowEtagHeaderFilter());
        reg.addUrlPatterns("/api/*");
        reg.setOrder(ORDER);
        return reg;
    }

    @Bean
    FilterRegistrationBean<OncePerRequestFilter> apiCacheControlFilter() {
        FilterRegistrationBean<OncePerRequestFilter> reg = new FilterRegistrationBean<>(new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                    throws ServletException, IOException {
                if (isCacheable(req)) res.setHeader(HttpHeaders.CACHE_CONTROL, "private, no-cache");
                chain.doFilter(req, res);
            }
        });
        reg.addUrlPatterns("/api/*");
        reg.setOrder(ORDER + 1);
        return reg;
    }

    static boolean isCacheable(HttpServletRequest req) {
        if (!"GET".equals(req.getMethod())) return false;
        String path = req.getRequestURI().substring(req.getContextPath().length());
        return !(path.equals("/api/me") || path.startsWith("/api/me/")
                || path.startsWith("/api/admin/") || path.startsWith("/api/auth/")
                // η φωτογραφία προφίλ ορίζει μόνη της cache 30 ημερών (το URL αλλάζει με κάθε νέα)
                || path.startsWith("/api/users/")
                // οι χορηγοί ορίζουν μόνοι τους public cache (λίστα 1 ώρα, λογότυπα 1 μέρα)
                || path.equals("/api/sponsors") || path.startsWith("/api/sponsors/"));
    }
}
