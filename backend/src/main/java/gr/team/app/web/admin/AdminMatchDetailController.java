package gr.team.app.web.admin;

import gr.team.app.dto.MatchDetailDtos.EventRequest;
import gr.team.app.dto.MatchDetailDtos.LineupRequest;
import gr.team.app.dto.MatchDetailDtos.MatchDetails;
import gr.team.app.service.MatchDetailService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Γκολ, κάρτες, αλλαγές και σύνθεση ενός αγώνα. Όλα επιστρέφουν τις ενημερωμένες λεπτομέρειες. */
@RestController
@RequestMapping("/api/admin/matches/{matchId}")
public class AdminMatchDetailController {

    private final MatchDetailService details;

    public AdminMatchDetailController(MatchDetailService details) {
        this.details = details;
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    public MatchDetails addEvent(@PathVariable String matchId, @Valid @RequestBody EventRequest req) {
        return details.addEvent(matchId, req);
    }

    @PutMapping("/events/{eventId}")
    public MatchDetails updateEvent(@PathVariable String matchId, @PathVariable String eventId,
                                    @Valid @RequestBody EventRequest req) {
        return details.updateEvent(matchId, eventId, req);
    }

    @DeleteMapping("/events/{eventId}")
    public MatchDetails deleteEvent(@PathVariable String matchId, @PathVariable String eventId) {
        return details.deleteEvent(matchId, eventId);
    }

    @PutMapping("/lineup")
    public MatchDetails saveLineup(@PathVariable String matchId, @Valid @RequestBody LineupRequest req) {
        return details.saveLineup(matchId, req);
    }
}
