package gr.team.app.model;

import gr.team.app.enums.Role;
import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * Χρήστης του app (παίκτης, γονέας, φίλαθλος: όλοι ίδιοι) ή ο admin.
 * Εγγραφή ανοιχτή, χωρίς έγκριση. Ο κωδικός αποθηκεύεται ΜΟΝΟ ως hash (BCrypt).
 */
@Entity
@Table(name = "app_users")
public class AppUser {

    @Id
    @RandomId(prefix = "US")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role = Role.USER;

    /** Γίνεται true όταν ο χρήστης πατήσει τον σύνδεσμο επιβεβαίωσης στο email. */
    private boolean emailVerified = false;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    /**
     * Αλλάζει κάθε φορά που ανεβαίνει νέα φωτογραφία (null = χωρίς φωτογραφία).
     * Μπαίνει στο URL της εικόνας, ώστε ο browser να μη δείχνει την παλιά από την cache.
     */
    private Long avatarVersion;

    /**
     * Κωδικός μέλους: 10ψήφιος, μοναδικός. Τον λέει ο χρήστης στον admin όταν πληρώνει με μετρητά
     * ή παραλαμβάνει δώρο, για να είναι σίγουρο ότι η καταχώριση γίνεται στον σωστό λογαριασμό.
     */
    @Column(length = 10, unique = true)
    private String memberCode;

    protected AppUser() { }

    public AppUser(String fullName, String email, String passwordHash) {
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    /** Ασφάλεια: αν δεν έχει δοθεί κωδικός από το MemberCodeService, δίνεται τυχαίος (η στήλη είναι unique). */
    @PrePersist
    void ensureMemberCode() {
        if (memberCode == null) memberCode = gr.team.app.service.MemberCodeService.randomCode();
    }

    public boolean isAdmin() { return role == Role.ADMIN; }

    public String getId() { return id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public boolean isEmailVerified() { return emailVerified; }
    public void setEmailVerified(boolean emailVerified) { this.emailVerified = emailVerified; }
    public Instant getCreatedAt() { return createdAt; }
    public Long getAvatarVersion() { return avatarVersion; }
    public void setAvatarVersion(Long avatarVersion) { this.avatarVersion = avatarVersion; }
    public String getMemberCode() { return memberCode; }
    public void setMemberCode(String memberCode) { this.memberCode = memberCode; }
}
