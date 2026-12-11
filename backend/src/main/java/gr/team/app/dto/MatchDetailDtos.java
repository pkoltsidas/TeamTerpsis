package gr.team.app.dto;

import gr.team.app.dto.LeagueDtos.MatchResponse;
import gr.team.app.model.LineupEntry;
import gr.team.app.model.MatchEvent;
import gr.team.app.model.MatchEventType;
import gr.team.app.model.Player;
import gr.team.app.model.Position;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Λεπτομέρειες αγώνα: γεγονότα (γκολ, κάρτες, αλλαγές) και σύνθεση. */
public final class MatchDetailDtos {

    private MatchDetailDtos() { }

    /**
     * Νέο γεγονός. Για δικό μας παίκτη δίνεις playerId (από το ρόστερ),
     * για αντίπαλο playerName. otherPlayer = ασίστ σε γκολ, αυτός που βγαίνει σε αλλαγή.
     */
    public record EventRequest(
            @NotNull MatchEventType type,
            @NotNull @Min(1) @Max(150) Integer minute,
            @NotBlank String teamId,
            String playerId,
            @Size(max = 80) String playerName,
            String otherPlayerId,
            @Size(max = 80) String otherPlayerName
    ) { }

    public record EventResponse(
            String id, MatchEventType type, String typeLabel, int minute,
            String teamId, boolean homeTeam,
            String playerId, String playerName,
            String otherPlayerId, String otherPlayerName
    ) {
        public static EventResponse from(MatchEvent e) {
            return new EventResponse(e.getId(), e.getType(), e.getType().getLabel(), e.getMinute(),
                    e.getTeam().getId(), e.getTeam().getId().equals(e.getMatch().getHomeTeam().getId()),
                    e.getPlayer() != null ? e.getPlayer().getId() : null, e.displayPlayer(),
                    e.getOtherPlayer() != null ? e.getOtherPlayer().getId() : null, e.displayOtherPlayer());
        }
    }

    /** Ένας παίκτης της αποστολής με τον αριθμό του στον αγώνα. */
    public record LineupSlot(
            @NotBlank String playerId,
            @NotNull(message = "κάθε παίκτης της σύνθεσης χρειάζεται αριθμό")
            @Min(value = 1, message = "ο αριθμός είναι από 1 έως 20")
            @Max(value = 20, message = "ο αριθμός είναι από 1 έως 20") Integer number
    ) { }

    /** Ολόκληρη η σύνθεση μαζί: αντικαθιστά την προηγούμενη. */
    public record LineupRequest(
            @NotNull List<@Valid @NotNull LineupSlot> starters,
            @NotNull List<@Valid @NotNull LineupSlot> bench
    ) { }

    /** number = αριθμός στον αγώνα· shirtNumber = ο αριθμός του στο ρόστερ. */
    public record LineupPlayer(String playerId, String fullName, Integer number, Integer shirtNumber, Position position, String positionLabel) {
        public static LineupPlayer from(LineupEntry l) {
            Player p = l.getPlayer();
            return new LineupPlayer(p.getId(), p.getFullName(), l.getNumber(), p.getShirtNumber(), p.getPosition(), p.getPosition().getLabel());
        }
    }

    public record MatchDetails(
            MatchResponse match,
            List<EventResponse> events,
            List<LineupPlayer> starters,
            List<LineupPlayer> bench
    ) { }
}
