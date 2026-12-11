package gr.team.app.dto;

import gr.team.app.dto.LeagueDtos.MatchResponse;
import gr.team.app.dto.PlayerDtos.PlayerResponse;
import gr.team.app.model.Position;

import java.util.List;

/** Στατιστικά παικτών: βγαίνουν από τις συνθέσεις και τα γεγονότα των ολοκληρωμένων αγώνων. */
public final class PlayerStatsDtos {

    private PlayerStatsDtos() { }

    /** Σύνολα σεζόν ενός παίκτη (μία γραμμή του πίνακα στατιστικών). */
    public record PlayerStats(
            String playerId, String fullName, Integer shirtNumber,
            Position position, String positionLabel, String photoUrl,
            int appearances, int starts, int minutes,
            int goals, int assists, int yellowCards, int redCards
    ) { }

    /** Ο παίκτης σε έναν αγώνα. */
    public record PlayerMatchLine(
            MatchResponse match, boolean started, int minutes,
            int goals, int assists, int yellowCards, int redCards
    ) { }

    /** Η σελίδα του παίκτη: στοιχεία, σύνολα, και αγώνας-αγώνας (πιο πρόσφατος πρώτος). */
    public record PlayerProfile(PlayerResponse player, PlayerStats totals, List<PlayerMatchLine> matches) { }
}
