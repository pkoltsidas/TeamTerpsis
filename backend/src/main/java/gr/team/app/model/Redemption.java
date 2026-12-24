package gr.team.app.model;

import gr.team.app.enums.RedemptionStatus;
import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * Αίτημα εξαργύρωσης. Όνομα δώρου, κόστος και στοιχεία χρήστη κρατιούνται όπως ήταν τη στιγμή του αιτήματος,
 * ώστε μια αλλαγή στον κατάλογο να μην αλλάζει όσα έχουν ήδη ζητηθεί.
 * Οι πόντοι αφαιρούνται μόνο όταν ο admin το ολοκληρώσει· μέχρι τότε απλώς δεσμεύονται.
 */
@Entity
@Table(name = "redemptions", indexes = {
        @Index(name = "ix_redemptions_user", columnList = "userId"),
        @Index(name = "ix_redemptions_status", columnList = "status")
})
public class Redemption {

    @Id
    @RandomId(prefix = "RD")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @Column(nullable = false, length = RandomIdGenerator.LENGTH)
    private String userId;

    @Column(nullable = false)
    private String userName;

    @Column(nullable = false)
    private String userEmail;

    @Column(length = RandomIdGenerator.LENGTH)
    private String rewardId;

    @Column(nullable = false, length = 100)
    private String rewardName;

    @Column(nullable = false)
    private int costPoints;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RedemptionStatus status = RedemptionStatus.PENDING;

    /** Σημείωση του admin (π.χ. «παραλαβή στην προπόνηση Τρίτης», «μέγεθος 10-12»). */
    @Column(length = 200)
    private String adminNote;

    @Column(nullable = false, updatable = false)
    private Instant requestedAt = Instant.now();

    private Instant resolvedAt;

    protected Redemption() { }

    public Redemption(AppUser user, Reward reward) {
        this.userId = user.getId();
        this.userName = user.getFullName();
        this.userEmail = user.getEmail();
        this.rewardId = reward.getId();
        this.rewardName = reward.getName();
        this.costPoints = reward.getCostPoints();
    }

    public boolean isPending() { return status == RedemptionStatus.PENDING; }

    public void resolve(RedemptionStatus status, String adminNote) {
        if (!isPending()) throw new IllegalArgumentException("Το αίτημα έχει ήδη διεκπεραιωθεί");
        this.status = status;
        this.adminNote = adminNote;
        this.resolvedAt = Instant.now();
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getUserName() { return userName; }
    public String getUserEmail() { return userEmail; }
    public String getRewardId() { return rewardId; }
    public String getRewardName() { return rewardName; }
    public int getCostPoints() { return costPoints; }
    public RedemptionStatus getStatus() { return status; }
    public String getAdminNote() { return adminNote; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getResolvedAt() { return resolvedAt; }
}
