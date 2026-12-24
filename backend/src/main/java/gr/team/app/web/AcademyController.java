package gr.team.app.web;

import gr.team.app.dto.AcademyDtos.AcademyMatchView;
import gr.team.app.dto.AcademyDtos.AcademyResponse;
import gr.team.app.service.AcademyService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Η δημόσια σελίδα «Ακαδημία»: μόνο ανάγνωση, χωρίς σύνδεση. */
@RestController
@RequestMapping("/api/academy")
public class AcademyController {

    private final AcademyService academy;

    public AcademyController(AcademyService academy) {
        this.academy = academy;
    }

    @GetMapping
    public AcademyResponse page() {
        return academy.page();
    }

    /** ?group=<id> για ένα τμήμα· χωρίς group → όλοι. */
    @GetMapping("/matches")
    public List<AcademyMatchView> matches(@RequestParam(required = false) String group) {
        return academy.publicMatches(group == null || group.isBlank() ? null : group);
    }
}
