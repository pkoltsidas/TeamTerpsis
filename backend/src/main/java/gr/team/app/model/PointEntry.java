package gr.team.app.model;

import gr.team.app.enums.PointReason;
import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * Μία κίνηση στο «πορτοφόλι» πόντων ενός χρήστη (θετική ή αρνητική). Το υπόλοιπο = άθροισμα των κινήσεων.
 * Οι αναφορές (γεγονός, αγώνας, πληρωμή, εξαργύρωση) είναι απλά ids χωρίς foreign key: αν σβηστεί ένα γκολ
 * σβήνονται και οι πόντοι του, ενώ οι εξαργυρώσεις και οι πληρωμές μένουν στο ιστορικό.
 */
@Entity
@Table(name = "point_entries", indexes = {
        @Index(name = "ix_points_user", columnList = "userId"),
        @Index(name = "ix_points_event", columnList = "eventId"),
        @Index(name = "ix_points_match", columnList = "matchId")
})
public class PointEntry {

    @Id
    @RandomId(prefix = "PE")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @Column(nullable = false, length = RandomIdGenerator.LENGTH)
    private String userId;

    /** Θετικοί = κέρδος, αρνητικοί = αφαίρεση. */
    @Column(nullable = false)
    private int points;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PointReason reason;

    /** Τι φαίνεται στο ιστορικό, π.χ. «Γκολ: Νίκος Παπαδόπουλος · Τερψιθέα 2 – 1 Αντίπαλος». */
    @Column(nullable = false, length = 300)
    private String description;

    @Column(length = RandomIdGenerator.LENGTH)
    private String eventId;

    @Column(length = RandomIdGenerator.LENGTH)
    private String matchId;

    @Column(length = RandomIdGenerator.LENGTH)
    private String paymentId;

    @Column(length = RandomIdGenerator.LENGTH)
    private String redemptionId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected PointEntry() { }

    public PointEntry(String userId, int points, PointReason reason, String description) {
        this.userId = userId;
        this.points = points;
        this.reason = reason;
        this.description = description.length() > 300 ? description.substring(0, 300) : description;
    }

    public PointEntry forEvent(String matchId, String eventId) {
        this.matchId = matchId;
        this.eventId = eventId;
        return this;
    }

    public PointEntry forPayment(String paymentId) {
        this.paymentId = paymentId;
        return this;
    }

    public PointEntry forRedemption(String redemptionId) {
        this.redemptionId = redemptionId;
        return this;
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public int getPoints() { return points; }
    public PointReason getReason() { return reason; }
    public String getDescription() { return description; }
    public String getEventId() { return eventId; }
    public String getMatchId() { return matchId; }
    public String getPaymentId() { return paymentId; }
    public String getRedemptionId() { return redemptionId; }
    public Instant getCreatedAt() { return createdAt; }
}
