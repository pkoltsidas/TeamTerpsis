package gr.team.app.model;

import jakarta.persistence.*;

import java.time.Instant;

/** Οι ρυθμίσεις της συνδρομής. Υπάρχει μόνο μία γραμμή (id = 1)· μέχρι να την αλλάξει ο admin ισχύει το προεπιλεγμένο ποσό. */
@Entity
@Table(name = "subscription_settings")
public class SubscriptionSettings {

    public static final long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    /** Μηνιαίο ποσό σε λεπτά του ευρώ. */
    @Column(nullable = false)
    private int monthlyAmountCents;

    private Instant updatedAt;

    protected SubscriptionSettings() { }

    public SubscriptionSettings(int monthlyAmountCents) {
        this.monthlyAmountCents = monthlyAmountCents;
        this.updatedAt = Instant.now();
    }

    public void setMonthlyAmountCents(int monthlyAmountCents) {
        this.monthlyAmountCents = monthlyAmountCents;
        this.updatedAt = Instant.now();
    }

    public int getMonthlyAmountCents() { return monthlyAmountCents; }
    public Instant getUpdatedAt() { return updatedAt; }
}
