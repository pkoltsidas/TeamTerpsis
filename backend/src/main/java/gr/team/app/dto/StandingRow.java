package gr.team.app.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Μία γραμμή της βαθμολογίας. ΔΕΝ είναι entity: δεν αποθηκεύεται,
 * υπολογίζεται κάθε φορά από τα αποτελέσματα (StandingsService).
 */
public record StandingRow(
        int position,
        String teamId,
        String teamName,
        boolean ourTeam,
        int played,
        int wins,
        int draws,
        int losses,
        int goalsFor,
        int goalsAgainst,
        int points
) {
    @JsonProperty("goalDifference")
    public int goalDifference() { return goalsFor - goalsAgainst; }
}
