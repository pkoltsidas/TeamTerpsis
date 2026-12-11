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

    /**
     * Γκολ της ομάδας μας στους ολοκληρωμένους αγώνες.
     * Τα σύνολα (goalsFor / goalsAgainst) βγαίνουν από τα τελικά σκορ· ο χωρισμός σε ημίχρονα από τα
     * γεγονότα (Α' ημίχρονο: έως και το 45'), οπότε αν λείπουν γεγονότα τα ημίχρονα δεν αθροίζουν στο σύνολο.
     * minutesPerGoal: κάθε πόσα λεπτά σκοράρουμε (null αν δεν έχουμε γκολ).
     */
    public record TeamGoalStats(
            int matches, int minutesPlayed,
            int goalsFor, int goalsAgainst,
            Integer minutesPerGoal, Integer minutesPerGoalConceded,
            int goalsForFirstHalf, int goalsForSecondHalf,
            int goalsAgainstFirstHalf, int goalsAgainstSecondHalf
    ) { }

    /** Οι πρώτοι παίκτες σε μια κατηγορία (μόνο όσοι έχουν τιμή πάνω από 0). */
    public record Leaders(List<PlayerStats> minutes, List<PlayerStats> goals, List<PlayerStats> cards) { }

    /** Η σύνοψη της καρτέλας «Στατιστικά»: γκολ ομάδας και πρώτοι παίκτες. */
    public record StatsOverview(TeamGoalStats team, Leaders leaders) { }
}
