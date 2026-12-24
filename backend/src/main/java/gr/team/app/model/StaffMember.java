package gr.team.app.model;

import gr.team.app.enums.StaffRole;
import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

/** Μέλος του τεχνικού επιτελείου: προπονητής, γυμναστής, ιατρός. Εμφανίζεται στη σελίδα «Ρόστερ». */
@Entity
@Table(name = "staff_members")
public class StaffMember {

    @Id
    @RandomId(prefix = "SM")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @Column(nullable = false)
    private String firstName;

    @Column(nullable = false)
    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(name = "staff_role", nullable = false)
    private StaffRole role;

    private String photoUrl;

    /** false = έφυγε· κρύβεται από τη σελίδα χωρίς να σβηστεί. */
    private boolean active = true;

    protected StaffMember() { }

    public StaffMember(String firstName, String lastName, StaffRole role) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.role = role;
    }

    public String getFullName() { return firstName + " " + lastName; }

    public String getId() { return id; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public StaffRole getRole() { return role; }
    public void setRole(StaffRole role) { this.role = role; }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
