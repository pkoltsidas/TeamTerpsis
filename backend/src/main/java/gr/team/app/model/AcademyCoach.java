package gr.team.app.model;

import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

import java.util.LinkedHashSet;
import java.util.Set;

/** Προπονητής της ακαδημίας, με τα τμήματα που αναλαμβάνει. */
@Entity
@Table(name = "academy_coaches")
public class AcademyCoach {

    @Id
    @RandomId(prefix = "AC")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @Column(nullable = false)
    private String firstName;

    @Column(nullable = false)
    private String lastName;

    /** Ελεύθερο κείμενο, π.χ. «Υπεύθυνος ακαδημίας». */
    @Column(name = "coach_role", length = 80)
    private String role;

    private String photoUrl;

    @ManyToMany
    @JoinTable(name = "academy_coach_groups",
            joinColumns = @JoinColumn(name = "coach_id"),
            inverseJoinColumns = @JoinColumn(name = "group_id"))
    private Set<AcademyGroup> groups = new LinkedHashSet<>();

    private int sortOrder;

    /** false = έφυγε· κρύβεται από τη σελίδα χωρίς να σβηστεί. */
    private boolean active = true;

    protected AcademyCoach() { }

    public AcademyCoach(String firstName, String lastName) {
        this.firstName = firstName;
        this.lastName = lastName;
    }

    public String getFullName() { return firstName + " " + lastName; }

    public String getId() { return id; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public Set<AcademyGroup> getGroups() { return groups; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
