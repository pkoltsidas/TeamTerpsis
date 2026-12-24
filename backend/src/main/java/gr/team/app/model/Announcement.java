package gr.team.app.model;

import gr.team.app.enums.NewsSection;
import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;
import java.time.Instant;

/** Ανακοίνωση που ανεβάζει ο admin. Όλοι οι χρήστες τη βλέπουν. */
@Entity
@Table(name = "announcements")
public class Announcement {

    @Id
    @RandomId(prefix = "AN")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 20000)
    private String body;

    private String imageUrl;

    /** Καρφιτσωμένη: εμφανίζεται πρώτη, ό,τι ημερομηνία κι αν έχει. */
    private boolean pinned = false;

    /**
     * Ομάδα ή ακαδημία. Το default της στήλης βάζει TEAM στις ανακοινώσεις που υπήρχαν
     * πριν προστεθεί η ακαδημία (ddl-auto=update).
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20) default 'TEAM'")
    private NewsSection section = NewsSection.TEAM;

    @ManyToOne(optional = false)
    private AppUser author;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Announcement() { }

    public Announcement(String title, String body, AppUser author) {
        if (!author.isAdmin()) throw new IllegalArgumentException("Μόνο ο admin ανεβάζει ανακοινώσεις");
        this.title = title;
        this.body = body;
        this.author = author;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public boolean isPinned() { return pinned; }
    public void setPinned(boolean pinned) { this.pinned = pinned; }
    public NewsSection getSection() { return section; }
    public void setSection(NewsSection section) { this.section = section; }
    public AppUser getAuthor() { return author; }
    public Instant getCreatedAt() { return createdAt; }
}
