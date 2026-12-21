package gr.team.app.dto;

import gr.team.app.model.Match;
import gr.team.app.model.MatchStatus;
import gr.team.app.model.Team;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** Ομάδες και αγώνες. */
public final class LeagueDtos {

    private LeagueDtos() { }

    public record TeamRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 1000) String logoUrl,
            boolean ourTeam
    ) { }

    public record TeamResponse(String id, String name, String logoUrl, boolean ourTeam) {
        public static TeamResponse from(Team t) {
            return new TeamResponse(t.getId(), t.getName(), t.getLogoUrl(), t.isOurTeam());
        }
    }

    public record MatchRequest(
            @NotBlank(message = "η γηπεδούχος ομάδα είναι υποχρεωτική") String homeTeamId,
            @NotBlank(message = "η φιλοξενούμενη ομάδα είναι υποχρεωτική") String awayTeamId,
            @NotNull(message = "η ημερομηνία και η ώρα είναι υποχρεωτικές") LocalDateTime kickoff,
            @Size(max = 200) String venue,
            @NotNull(message = "η αγωνιστική είναι υποχρεωτική") @Min(value = 1, message = "η αγωνιστική ξεκινά από το 1") Integer round
    ) { }

    /** Αλλαγή κατάστασης χωρίς σκορ: αναβολή ή επαναφορά σε προγραμματισμένο. */
    public record StatusRequest(@NotNull MatchStatus status) { }

    public record ResultRequest(
            @NotNull @Min(0) Integer homeScore,
            @NotNull @Min(0) Integer awayScore
    ) { }

    /**
     * Μία αγωνιστική με όλους τους αγώνες της· finished = πόσοι έχουν ήδη σκορ.
     * maxMatches = πόσοι αγώνες χωράνε (ομάδες / 2). bye = η ομάδα που έχει ρεπό
     * (μόνο με μονό αριθμό ομάδων και όταν η αγωνιστική έχει όλους τους αγώνες της).
     */
    public record RoundResponse(int round, int finished, int total, int maxMatches, TeamResponse bye,
                                java.util.List<MatchResponse> matches) { }

    /** Μία αγωνιστική χωρίς τους αγώνες της: για τη λίστα αγωνιστικών. */
    public record RoundSummary(int round, int finished, int total) { }

    public enum Outcome { WIN, DRAW, LOSS }

    public record MatchResponse(
            String id, TeamResponse homeTeam, TeamResponse awayTeam,
            LocalDateTime kickoff, String venue, Integer round,
            Integer homeScore, Integer awayScore, MatchStatus status,
            /** Αποτέλεσμα από τη δική μας σκοπιά· null αν δεν παίξαμε ή δεν έχει τελειώσει. */
            Outcome outcome
    ) {
        public static MatchResponse from(Match m) {
            return new MatchResponse(m.getId(),
                    TeamResponse.from(m.getHomeTeam()), TeamResponse.from(m.getAwayTeam()),
                    m.getKickoff(), m.getVenue(), m.getRound(),
                    m.getHomeScore(), m.getAwayScore(), m.getStatus(), outcomeFor(m));
        }

        private static Outcome outcomeFor(Match m) {
            if (m.getStatus() != MatchStatus.FINISHED || !m.involvesOurTeam()) return null;
            int ours = m.getHomeTeam().isOurTeam() ? m.getHomeScore() : m.getAwayScore();
            int theirs = m.getHomeTeam().isOurTeam() ? m.getAwayScore() : m.getHomeScore();
            return ours > theirs ? Outcome.WIN : ours == theirs ? Outcome.DRAW : Outcome.LOSS;
        }
    }
}
