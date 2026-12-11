package gr.team.app.dto;

import gr.team.app.dto.AnnouncementDtos.AnnouncementResponse;
import gr.team.app.dto.LeagueDtos.MatchResponse;

import java.util.List;

/** Όλα όσα χρειάζεται η Αρχική οθόνη, σε μία κλήση. Τα πεδία μπορεί να είναι null. */
public record HomeResponse(
        MatchResponse nextMatch,
        MatchResponse lastResult,
        StandingRow ourStanding,
        List<AnnouncementResponse> latestAnnouncements
) { }
