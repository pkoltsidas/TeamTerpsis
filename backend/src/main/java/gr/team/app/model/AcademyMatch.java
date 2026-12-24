package gr.team.app.model;

import gr.team.app.enums.MatchStatus;
import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * Αγώνας ενός τμήματος της ακαδημίας. Μόνο αντίπαλος, ώρα και σκορ:
 * χωρίς γεγονότα, σύνθεση ή βαθμολογία (κανένα στοιχείο των παιδιών).
 */
@Entity
@Table(name = "academy_matches")
public class AcademyMatch {

    @Id
    @RandomId(prefix = "AM")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @ManyToOne(optional = false)
    private AcademyGroup group;

    @Column(nullable = false, length = 100)
    private String opponent;

    @Column(nullable = false)
    private Instant kickoff;

    /** true = παίζουμε εντός έδρας. */
    private boolean home = true;

    @Column(length = 120)
    private String venue;

    /** π.χ. «Φιλικό», «Πρωτάθλημα ΕΠΣΑΝΑ»· προαιρετικό. */
    @Column(length = 80)
    private String competition;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MatchStatus status = MatchStatus.SCHEDULED;

    /** Υποχρεωτικά μόνο όταν ο αγώνας τελείωσε. */
    private Integer ourGoals;
    private Integer theirGoals;

    protected AcademyMatch() { }

    public AcademyMatch(AcademyGroup group, String opponent, Instant kickoff) {
        this.group = group;
        this.opponent = opponent;
        this.kickoff = kickoff;
    }

    /** Αλλάζει κατάσταση και σκορ μαζί, ώστε τελειωμένος αγώνας να έχει πάντα σκορ. */
    public void setResult(MatchStatus status, Integer ourGoals, Integer theirGoals) {
        if (status == MatchStatus.FINISHED && (ourGoals == null || theirGoals == null)) {
            throw new IllegalArgumentException("Για τελειωμένο αγώνα χρειάζεται το σκορ");
        }
        this.status = status;
        this.ourGoals = status == MatchStatus.FINISHED ? ourGoals : null;
        this.theirGoals = status == MatchStatus.FINISHED ? theirGoals : null;
    }

    public String getId() { return id; }
    public AcademyGroup getGroup() { return group; }
    public void setGroup(AcademyGroup group) { this.group = group; }
    public String getOpponent() { return opponent; }
    public void setOpponent(String opponent) { this.opponent = opponent; }
    public Instant getKickoff() { return kickoff; }
    public void setKickoff(Instant kickoff) { this.kickoff = kickoff; }
    public boolean isHome() { return home; }
    public void setHome(boolean home) { this.home = home; }
    public String getVenue() { return venue; }
    public void setVenue(String venue) { this.venue = venue; }
    public String getCompetition() { return competition; }
    public void setCompetition(String competition) { this.competition = competition; }
    public MatchStatus getStatus() { return status; }
    public Integer getOurGoals() { return ourGoals; }
    public Integer getTheirGoals() { return theirGoals; }
}
