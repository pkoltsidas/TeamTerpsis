package gr.team.app.model;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Τα κείμενα της σελίδας «Ακαδημία». Υπάρχει μόνο μία γραμμή (id = 1).
 * Οι εγγραφές της ακαδημίας γίνονται σε άλλο σύστημα: εδώ κρατάμε μόνο τον σύνδεσμο.
 */
@Entity
@Table(name = "academy_settings")
public class AcademySettings {

    public static final long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    @Column(length = 2000)
    private String intro;

    /** Σύνδεσμος για τις εγγραφές (μόνο https://)· προαιρετικός. */
    @Column(length = 500)
    private String registrationUrl;

    @Column(length = 40)
    private String contactPhone;

    @Column(length = 120)
    private String contactEmail;

    private Instant updatedAt;

    public AcademySettings() { }

    public void update(String intro, String registrationUrl, String contactPhone, String contactEmail) {
        this.intro = intro;
        this.registrationUrl = registrationUrl;
        this.contactPhone = contactPhone;
        this.contactEmail = contactEmail;
        this.updatedAt = Instant.now();
    }

    public String getIntro() { return intro; }
    public String getRegistrationUrl() { return registrationUrl; }
    public String getContactPhone() { return contactPhone; }
    public String getContactEmail() { return contactEmail; }
    public Instant getUpdatedAt() { return updatedAt; }
}
