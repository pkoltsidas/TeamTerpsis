package gr.team.app.model;

import jakarta.persistence.*;

/**
 * Η φωτογραφία προφίλ ενός χρήστη. Ξεχωριστός πίνακας, ώστε τα bytes να μη φορτώνονται
 * κάθε φορά που φορτώνεται ο χρήστης (το JwtAuthFilter τον φορτώνει σε κάθε αίτημα).
 */
@Entity
@Table(name = "user_avatars")
public class UserAvatar {

    /** Ίδιο με το id του χρήστη. */
    @Id
    @Column(length = 12)
    private String userId;

    @Column(nullable = false)
    private String contentType;

    /** Μικρή εικόνα: το frontend την κόβει σε 256×256 πριν την ανεβάσει. */
    @Column(nullable = false, length = UserAvatar.MAX_BYTES)
    private byte[] data;

    public static final int MAX_BYTES = 2 * 1024 * 1024;

    protected UserAvatar() { }

    public UserAvatar(String userId, String contentType, byte[] data) {
        this.userId = userId;
        this.contentType = contentType;
        this.data = data;
    }

    public void replace(String contentType, byte[] data) {
        this.contentType = contentType;
        this.data = data;
    }

    public String getUserId() { return userId; }
    public String getContentType() { return contentType; }
    public byte[] getData() { return data; }
}
