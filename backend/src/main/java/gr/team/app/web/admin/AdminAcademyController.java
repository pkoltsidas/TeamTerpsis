package gr.team.app.web.admin;

import gr.team.app.dto.AcademyDtos.*;
import gr.team.app.service.AcademyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Ακαδημία: τμήματα (με τις ώρες τους), προπονητές, αγώνες, ρυθμίσεις σελίδας. */
@RestController
@RequestMapping("/api/admin/academy")
public class AdminAcademyController {

    private final AcademyService academy;

    public AdminAcademyController(AcademyService academy) {
        this.academy = academy;
    }

    // ---------- Τμήματα ----------

    /** Όλα, και τα ανενεργά. */
    @GetMapping("/groups")
    public List<GroupAdmin> groups() {
        return academy.allGroups();
    }

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    public GroupAdmin createGroup(@Valid @RequestBody GroupRequest req) {
        return academy.createGroup(req);
    }

    @PutMapping("/groups/{id}")
    public GroupAdmin updateGroup(@PathVariable String id, @Valid @RequestBody GroupRequest req) {
        return academy.updateGroup(id, req);
    }

    @PutMapping("/groups/order")
    public List<GroupAdmin> reorderGroups(@Valid @RequestBody GroupOrderRequest req) {
        return academy.reorderGroups(req);
    }

    @DeleteMapping("/groups/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteGroup(@PathVariable String id) {
        academy.deleteGroup(id);
    }

    // ---------- Προπονητές ----------

    @GetMapping("/coaches")
    public List<CoachAdmin> coaches() {
        return academy.allCoaches();
    }

    @PostMapping("/coaches")
    @ResponseStatus(HttpStatus.CREATED)
    public CoachAdmin createCoach(@Valid @RequestBody CoachRequest req) {
        return academy.createCoach(req);
    }

    @PutMapping("/coaches/{id}")
    public CoachAdmin updateCoach(@PathVariable String id, @Valid @RequestBody CoachRequest req) {
        return academy.updateCoach(id, req);
    }

    @DeleteMapping("/coaches/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCoach(@PathVariable String id) {
        academy.deleteCoach(id);
    }

    // ---------- Αγώνες ----------

    @GetMapping("/matches")
    public List<AcademyMatchView> matches() {
        return academy.allMatches();
    }

    @PostMapping("/matches")
    @ResponseStatus(HttpStatus.CREATED)
    public AcademyMatchView createMatch(@Valid @RequestBody MatchRequest req) {
        return academy.createMatch(req);
    }

    @PutMapping("/matches/{id}")
    public AcademyMatchView updateMatch(@PathVariable String id, @Valid @RequestBody MatchRequest req) {
        return academy.updateMatch(id, req);
    }

    @DeleteMapping("/matches/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMatch(@PathVariable String id) {
        academy.deleteMatch(id);
    }

    // ---------- Ρυθμίσεις ----------

    @GetMapping("/settings")
    public SettingsResponse settings() {
        return academy.settings();
    }

    @PutMapping("/settings")
    public SettingsResponse updateSettings(@Valid @RequestBody SettingsRequest req) {
        return academy.updateSettings(req);
    }
}
