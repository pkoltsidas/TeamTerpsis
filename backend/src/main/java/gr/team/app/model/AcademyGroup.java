package gr.team.app.model;

import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Τμήμα της ακαδημίας (π.χ. «Κ12»), με τις ώρες προπονήσεών του.
 * Χωρίς κανένα στοιχείο των παιδιών: μόνο όνομα τμήματος, έτη γέννησης και πρόγραμμα.
 */
@Entity
@Table(name = "academy_groups")
public class AcademyGroup {

    @Id
    @RandomId(prefix = "AG")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @Column(nullable = false, unique = true, length = 40)
    private String name;

    /** Έτη γέννησης, π.χ. 2013–2014· προαιρετικά. */
    private Integer birthYearFrom;
    private Integer birthYearTo;

    @Column(length = 500)
    private String description;

    /** Σειρά εμφάνισης (μικρότερο = πρώτο). */
    private int sortOrder;

    /** false = κρύβεται από τη σελίδα χωρίς να σβηστεί. */
    private boolean active = true;

    /** Οι ώρες προπονήσεων· σβήνονται μαζί με το τμήμα. */
    @OneToMany(mappedBy = "group", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AcademySession> sessions = new ArrayList<>();

    protected AcademyGroup() { }

    public AcademyGroup(String name) {
        this.name = name;
    }

    /** Αντικαθιστά όλες τις ώρες του τμήματος. */
    public void replaceSessions(List<AcademySession> next) {
        sessions.clear();
        for (AcademySession s : next) {
            s.setGroup(this);
            sessions.add(s);
        }
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getBirthYearFrom() { return birthYearFrom; }
    public void setBirthYearFrom(Integer birthYearFrom) { this.birthYearFrom = birthYearFrom; }
    public Integer getBirthYearTo() { return birthYearTo; }
    public void setBirthYearTo(Integer birthYearTo) { this.birthYearTo = birthYearTo; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public List<AcademySession> getSessions() { return sessions; }
}
