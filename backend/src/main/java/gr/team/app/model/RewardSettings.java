package gr.team.app.model;

import jakarta.persistence.*;

import java.time.Instant;

/** Πόσους πόντους δίνει κάθε ενέργεια. Μία γραμμή (id = 1)· ο admin τους αλλάζει, ισχύουν για ό,τι γίνει από εκεί και πέρα. */
@Entity
@Table(name = "reward_settings")
public class RewardSettings {

    public static final long SINGLETON_ID = 1L;

    public static final int DEFAULT_GOAL = 10;
    public static final int DEFAULT_ASSIST = 5;
    public static final int DEFAULT_ON_TIME_MONTH = 20;
    public static final int DEFAULT_CLEAN_SHEET = 10;
    public static final int DEFAULT_PENALTY_SAVE = 10;

    @Id
    private Long id = SINGLETON_ID;

    @Column(nullable = false)
    private int pointsPerGoal;

    @Column(nullable = false)
    private int pointsPerAssist;

    /** Ανά μήνα συνδρομής που πληρώνεται στην ώρα του. */
    @Column(nullable = false)
    private int pointsPerOnTimeMonth;

    /** Ανά αγώνα χωρίς γκολ παθητικό, στον τερματοφύλακα που αγωνίστηκε. Null σε παλιές βάσεις = προεπιλογή. */
    private Integer pointsPerCleanSheet;

    /** Ανά πέναλτι που απέκρουσε ο τερματοφύλακας. Null σε παλιές βάσεις = προεπιλογή. */
    private Integer pointsPerPenaltySave;

    private Instant updatedAt;

    protected RewardSettings() { }

    public RewardSettings(int pointsPerGoal, int pointsPerAssist, int pointsPerOnTimeMonth,
                          int pointsPerCleanSheet, int pointsPerPenaltySave) {
        update(pointsPerGoal, pointsPerAssist, pointsPerOnTimeMonth, pointsPerCleanSheet, pointsPerPenaltySave);
    }

    public static RewardSettings defaults() {
        return new RewardSettings(DEFAULT_GOAL, DEFAULT_ASSIST, DEFAULT_ON_TIME_MONTH, DEFAULT_CLEAN_SHEET, DEFAULT_PENALTY_SAVE);
    }

    public void update(int pointsPerGoal, int pointsPerAssist, int pointsPerOnTimeMonth,
                       int pointsPerCleanSheet, int pointsPerPenaltySave) {
        this.pointsPerGoal = pointsPerGoal;
        this.pointsPerAssist = pointsPerAssist;
        this.pointsPerOnTimeMonth = pointsPerOnTimeMonth;
        this.pointsPerCleanSheet = pointsPerCleanSheet;
        this.pointsPerPenaltySave = pointsPerPenaltySave;
        this.updatedAt = Instant.now();
    }

    public int getPointsPerGoal() { return pointsPerGoal; }
    public int getPointsPerAssist() { return pointsPerAssist; }
    public int getPointsPerOnTimeMonth() { return pointsPerOnTimeMonth; }
    public int getPointsPerCleanSheet() { return pointsPerCleanSheet != null ? pointsPerCleanSheet : DEFAULT_CLEAN_SHEET; }
    public int getPointsPerPenaltySave() { return pointsPerPenaltySave != null ? pointsPerPenaltySave : DEFAULT_PENALTY_SAVE; }
    public Instant getUpdatedAt() { return updatedAt; }
}
