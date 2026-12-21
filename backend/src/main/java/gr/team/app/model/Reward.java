package gr.team.app.model;

import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

import java.time.Instant;

/** Ένα δώρο του καταλόγου (π.χ. δωρεάν εισιτήριο, φανέλα της ομάδας) και πόσους πόντους κοστίζει. */
@Entity
@Table(name = "rewards")
public class Reward {

    @Id
    @RandomId(prefix = "RW")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private int costPoints;

    /** Ανενεργό = δεν φαίνεται στους χρήστες (π.χ. τελείωσαν οι φανέλες). */
    private boolean active = true;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Reward() { }

    public Reward(String name, String description, int costPoints) {
        update(name, description, costPoints, true);
    }

    public void update(String name, String description, int costPoints, boolean active) {
        this.name = name;
        this.description = description;
        this.costPoints = costPoints;
        this.active = active;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public int getCostPoints() { return costPoints; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
}
