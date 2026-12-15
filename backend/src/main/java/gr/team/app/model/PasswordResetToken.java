package gr.team.app.model;

import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * Σύνδεσμος επαναφοράς κωδικού. Αποθηκεύεται ΜΟΝΟ το SHA-256 του token: αν διαρρεύσει η βάση,
 * τα tokens δεν μπορούν να χρησιμοποιηθούν. Μίας χρήσης και με λήξη.
 */
@Entity
@Table(name = "password_reset_tokens", indexes = @Index(name = "ix_prt_user", columnList = "userId"))
public class PasswordResetToken {

    @Id
    @RandomId(prefix = "PR")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @Column(nullable = false, length = RandomIdGenerator.LENGTH)
    private String userId;

    /** SHA-256 (hex) του token που στάλθηκε στο email. */
    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected PasswordResetToken() { }

    public PasswordResetToken(String userId, String tokenHash, Instant expiresAt) {
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public boolean isExpired(Instant now) { return !now.isBefore(expiresAt); }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getTokenHash() { return tokenHash; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
}
