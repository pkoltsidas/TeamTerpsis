package gr.team.app.sponsor;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * Χορηγοί για το footer: ανοιχτά χωρίς σύνδεση (τα λογότυπα φορτώνονται με &lt;img&gt;, που δεν στέλνει token).
 * Ορίζουν μόνα τους την cache τους (βλ. HttpCacheConfig).
 */
@RestController
@RequestMapping("/api/sponsors")
public class SponsorController {

    /** Τι βλέπει το frontend: logoUrl είναι στο ίδιο domain (το CSP του Caddy το επιτρέπει). */
    public record SponsorResponse(String name, String logoUrl, String url) { }

    private final SponsorService sponsors;

    public SponsorController(SponsorService sponsors) {
        this.sponsors = sponsors;
    }

    @GetMapping
    public ResponseEntity<List<SponsorResponse>> list() {
        List<SponsorResponse> body = sponsors.list().stream()
                .map(s -> new SponsorResponse(s.name(),
                        "/api/sponsors/files/" + UriUtils.encodePathSegment(s.file(), StandardCharsets.UTF_8), s.url()))
                .toList();
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic()).body(body);
    }

    @GetMapping("/files/{file}")
    public ResponseEntity<Resource> file(@PathVariable String file) {
        SponsorService.Sponsor s = sponsors.file(file);
        return ResponseEntity.ok()
                .contentType(s.type())
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .header("X-Content-Type-Options", "nosniff")
                .body(sponsors.resource(s));
    }
}
