package gr.team.app.model;

import gr.team.app.dto.AboutDtos.AboutFact;
import gr.team.app.dto.AboutDtos.HistoryEvent;
import gr.team.app.dto.AboutDtos.TeamContact;
import gr.team.app.dto.AboutDtos.TeamValue;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Τα κείμενα της σελίδας «Σύλλογος». Υπάρχει μόνο μία γραμμή (id = 1).
 * Οι λίστες αποθηκεύονται ως JSON (jsonb στην PostgreSQL): είναι πάντα ένα ενιαίο
 * κείμενο που διαβάζεται και αλλάζει ολόκληρο, οπότε δεν χρειάζονται ξεχωριστοί πίνακες.
 */
@Entity
@Table(name = "team_profile")
public class TeamProfile {

    public static final long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<AboutFact> facts = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<String> intro = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<HistoryEvent> history = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "team_values", nullable = false)
    private List<TeamValue> values = new ArrayList<>();

    /** Nullable, ώστε να προστεθεί η στήλη και σε βάση που έχει ήδη γραμμή. */
    @JdbcTypeCode(SqlTypes.JSON)
    private TeamContact contact;

    private Instant updatedAt;

    public TeamProfile() { }

    public void replace(List<AboutFact> facts, List<String> intro, List<HistoryEvent> history, List<TeamValue> values,
                        TeamContact contact) {
        this.contact = contact;
        this.facts = new ArrayList<>(facts);
        this.intro = new ArrayList<>(intro);
        this.history = new ArrayList<>(history);
        this.values = new ArrayList<>(values);
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public List<AboutFact> getFacts() { return facts; }
    public List<String> getIntro() { return intro; }
    public List<HistoryEvent> getHistory() { return history; }
    public List<TeamValue> getValues() { return values; }
    public TeamContact getContact() { return contact != null ? contact : TeamContact.empty(); }
    public Instant getUpdatedAt() { return updatedAt; }
}
