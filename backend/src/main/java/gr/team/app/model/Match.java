package gr.team.app.model;

import gr.team.app.enums.MatchStatus;
import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Ένας αγώνας της κατηγορίας (όχι μόνο οι δικοί μας: όλοι, για τη βαθμολογία).
 * Το σκορ είναι null μέχρι να το περάσει ο admin.
 */
@Entity
@Table(name = "matches")
public class Match {

    @Id
    @RandomId(prefix = "MA")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @ManyToOne(optional = false)
    private Team homeTeam;

    @ManyToOne(optional = false)
    private Team awayTeam;

    @Column(nullable = false)
    private LocalDateTime kickoff;

    private String venue;

    /** Αγωνιστική (1, 2, 3, ...). */
    @Column(name = "round_no", nullable = false)
    private Integer round;

    private Integer homeScore;
    private Integer awayScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MatchStatus status = MatchStatus.SCHEDULED;

    /** Γκολ, κάρτες, αλλαγές. Σβήνονται μαζί με τον αγώνα. */
    @OneToMany(mappedBy = "match", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("minute ASC, createdAt ASC")
    private List<MatchEvent> events = new ArrayList<>();

    /** Η δική μας σύνθεση. Σβήνεται μαζί με τον αγώνα. */
    @OneToMany(mappedBy = "match", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LineupEntry> lineup = new ArrayList<>();

    protected Match() { }

    public Match(Team homeTeam, Team awayTeam, LocalDateTime kickoff, String venue, Integer round) {
        this.homeTeam = homeTeam;
        this.awayTeam = awayTeam;
        this.kickoff = kickoff;
        this.venue = venue;
        this.round = round;
    }

    /**
     * Ο admin περνάει (ή διορθώνει) το τελικό σκορ: ο αγώνας μετράει πλέον στη βαθμολογία.
     * Τα γκολ που έχουν ήδη καταχωριστεί δεν μπορεί να είναι περισσότερα από το νέο σκορ.
     */
    public void recordResult(int home, int away) {
        if (home < 0 || away < 0) throw new IllegalArgumentException("Το σκορ δεν μπορεί να είναι αρνητικό");
        checkGoalsFit(homeTeam, home);
        checkGoalsFit(awayTeam, away);
        this.homeScore = home;
        this.awayScore = away;
        this.status = MatchStatus.FINISHED;
    }

    /** Ακύρωση αποτελέσματος (π.χ. λάθος καταχώριση ή αναβολή). */
    public void clearResult(MatchStatus newStatus) {
        if (newStatus == MatchStatus.FINISHED) throw new IllegalArgumentException("Για FINISHED χρησιμοποίησε recordResult");
        this.homeScore = null;
        this.awayScore = null;
        this.status = newStatus;
    }

    /** Πόσα γκολ (γκολ, πέναλτι, αυτογκόλ υπέρ) έχουν καταχωριστεί για την ομάδα. */
    public int goalsRecordedFor(Team team) {
        return (int) events.stream()
                .filter(e -> e.getType().isGoal() && e.getTeam().getId().equals(team.getId()))
                .count();
    }

    /** Το τελικό σκορ της ομάδας (null αν δεν έχει περαστεί αποτέλεσμα). */
    public Integer scoreOf(Team team) {
        return homeTeam.getId().equals(team.getId()) ? homeScore : awayScore;
    }

    /** π.χ. «Τερψιθέα 2 – 1 Αντίπαλος» */
    public String scoreLine() {
        return homeTeam.getName() + " " + homeScore + " – " + awayScore + " " + awayTeam.getName();
    }

    private void checkGoalsFit(Team team, int score) {
        int recorded = goalsRecordedFor(team);
        if (recorded > score) {
            throw new IllegalArgumentException("Για την ομάδα " + team.getName() + " έχουν ήδη καταχωριστεί " + recorded
                    + " γκολ, ενώ το σκορ που δίνεις είναι " + score + ". Σβήσε πρώτα τα γκολ που περισσεύουν ή διόρθωσε το σκορ.");
        }
    }

    public boolean involvesOurTeam() {
        return homeTeam.isOurTeam() || awayTeam.isOurTeam();
    }

    public boolean involves(Team team) {
        return homeTeam.getId().equals(team.getId()) || awayTeam.getId().equals(team.getId());
    }

    public String getId() { return id; }
    public Team getHomeTeam() { return homeTeam; }
    public void setHomeTeam(Team homeTeam) { this.homeTeam = homeTeam; }
    public Team getAwayTeam() { return awayTeam; }
    public void setAwayTeam(Team awayTeam) { this.awayTeam = awayTeam; }
    public LocalDateTime getKickoff() { return kickoff; }
    public void setKickoff(LocalDateTime kickoff) { this.kickoff = kickoff; }
    public String getVenue() { return venue; }
    public void setVenue(String venue) { this.venue = venue; }
    public Integer getRound() { return round; }
    public void setRound(Integer round) { this.round = round; }
    public Integer getHomeScore() { return homeScore; }
    public Integer getAwayScore() { return awayScore; }
    public MatchStatus getStatus() { return status; }
    public List<MatchEvent> getEvents() { return events; }
    public List<LineupEntry> getLineup() { return lineup; }
}
