package gr.team.app.web.admin;

import gr.team.app.dto.LeagueDtos.MatchRequest;
import gr.team.app.dto.LeagueDtos.MatchResponse;
import gr.team.app.dto.LeagueDtos.ResultRequest;
import gr.team.app.dto.LeagueDtos.RoundResponse;
import gr.team.app.dto.LeagueDtos.RoundSummary;
import gr.team.app.dto.LeagueDtos.StatusRequest;
import gr.team.app.dto.LeagueDtos.TeamRequest;
import gr.team.app.dto.LeagueDtos.TeamResponse;
import gr.team.app.service.LeagueService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Ομάδες της κατηγορίας, πρόγραμμα αγώνων και αποτελέσματα. */
@RestController
@RequestMapping("/api/admin")
public class AdminLeagueController {

    private final LeagueService league;

    public AdminLeagueController(LeagueService league) {
        this.league = league;
    }

    // ---------- Ομάδες ----------

    @PostMapping("/teams")
    @ResponseStatus(HttpStatus.CREATED)
    public TeamResponse createTeam(@Valid @RequestBody TeamRequest req) {
        return league.createTeam(req);
    }

    @PutMapping("/teams/{id}")
    public TeamResponse updateTeam(@PathVariable String id, @Valid @RequestBody TeamRequest req) {
        return league.updateTeam(id, req);
    }

    @DeleteMapping("/teams/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTeam(@PathVariable String id) {
        league.deleteTeam(id);
    }

    // ---------- Αγώνες ----------

    /** Όλοι οι αγώνες ανά αγωνιστική, για την καταχώριση αποτελεσμάτων. */
    @GetMapping("/rounds")
    public List<RoundResponse> rounds() {
        return league.rounds();
    }

    /** Μόνο η λίστα των αγωνιστικών (αριθμός, σύνολο, με σκορ), χωρίς αγώνες. */
    @GetMapping("/rounds/summary")
    public List<RoundSummary> roundSummaries() {
        return league.roundSummaries();
    }

    /** Οι αγώνες μίας αγωνιστικής. */
    @GetMapping("/rounds/{round}")
    public RoundResponse round(@PathVariable int round) {
        return league.round(round);
    }

    @PostMapping("/matches")
    @ResponseStatus(HttpStatus.CREATED)
    public MatchResponse createMatch(@Valid @RequestBody MatchRequest req) {
        return league.createMatch(req);
    }

    @PutMapping("/matches/{id}")
    public MatchResponse updateMatch(@PathVariable String id, @Valid @RequestBody MatchRequest req) {
        return league.updateMatch(id, req);
    }

    /** Καταχώριση σκορ: ο αγώνας γίνεται FINISHED και μετράει στη βαθμολογία. */
    @PutMapping("/matches/{id}/result")
    public MatchResponse recordResult(@PathVariable String id, @Valid @RequestBody ResultRequest req) {
        return league.recordResult(id, req);
    }

    /** Αναβολή (POSTPONED) ή ακύρωση αποτελέσματος (SCHEDULED). */
    @PutMapping("/matches/{id}/status")
    public MatchResponse changeStatus(@PathVariable String id, @Valid @RequestBody StatusRequest req) {
        return league.changeStatus(id, req.status());
    }

    @DeleteMapping("/matches/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMatch(@PathVariable String id) {
        league.deleteMatch(id);
    }
}
