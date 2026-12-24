package gr.team.app.model;

import gr.team.app.enums.MatchEventType;
import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * Ένα γεγονός του αγώνα: γκολ, κάρτα ή αλλαγή.
 * Οι δικοί μας παίκτες δείχνουν στο ρόστερ (player / otherPlayer)· οι αντίπαλοι
 * δεν είναι στο ρόστερ, οπότε κρατάμε μόνο το όνομά τους (playerName / otherPlayerName).
 */
@Entity
@Table(name = "match_events")
public class MatchEvent {

    @Id
    @RandomId(prefix = "EV")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Match match;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false)
    private MatchEventType type;

    @Column(name = "event_minute", nullable = false)
    private int minute;

    /** Η ομάδα στην οποία ανήκει το γεγονός (για αυτογκόλ: αυτή που παίρνει το γκολ). */
    @ManyToOne(optional = false)
    private Team team;

    /** Σκόρερ / παίκτης που πήρε κάρτα / παίκτης που μπαίνει. */
    @ManyToOne
    private Player player;
    private String playerName;

    /** Ασίστ (σε γκολ) / παίκτης που βγαίνει (σε αλλαγή). */
    @ManyToOne
    private Player otherPlayer;
    private String otherPlayerName;

    /** Σειρά καταχώρισης για γεγονότα στο ίδιο λεπτό (το id είναι τυχαίο, δεν δείχνει σειρά). */
    private Instant createdAt = Instant.now();

    protected MatchEvent() { }

    public MatchEvent(Match match, MatchEventType type, int minute, Team team) {
        this.match = match;
        this.type = type;
        this.minute = minute;
        this.team = team;
    }

    /** Διόρθωση από τον admin· οι παίκτες αλλάζουν με setPlayer / setOtherPlayer. */
    public void update(MatchEventType type, int minute, Team team) {
        this.type = type;
        this.minute = minute;
        this.team = team;
    }

    /** Το όνομα που εμφανίζεται: από το ρόστερ αν είναι δικός μας, αλλιώς ό,τι γράφτηκε. */
    public String displayPlayer() { return player != null ? player.getFullName() : playerName; }
    public String displayOtherPlayer() { return otherPlayer != null ? otherPlayer.getFullName() : otherPlayerName; }

    public void setPlayer(Player player, String name) { this.player = player; this.playerName = player != null ? null : name; }
    public void setOtherPlayer(Player player, String name) { this.otherPlayer = player; this.otherPlayerName = player != null ? null : name; }

    public String getId() { return id; }
    public Match getMatch() { return match; }
    public MatchEventType getType() { return type; }
    public int getMinute() { return minute; }
    public Team getTeam() { return team; }
    public Player getPlayer() { return player; }
    public Player getOtherPlayer() { return otherPlayer; }
}
