package gr.team.app.model;

import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

import java.time.Instant;

/**
 * Κάθε φορά που ο χρήστης διαλέγει αγαπημένο παίκτη κρατιέται μία γραμμή (playerId null = χωρίς αγαπημένο).
 * Ο τρέχων αγαπημένος είναι η πιο πρόσφατη. Για τους πόντους ενός αγώνα μετράει ο αγαπημένος που είχε
 * τη στιγμή της σέντρας: όποιος αλλάζει παίκτη αφού δει ποιος σκόραρε δεν παίρνει πόντους.
 */
@Entity
@Table(name = "favorite_picks", indexes = @Index(name = "ix_favorite_user", columnList = "userId, pickedAt"))
public class FavoritePick {

    @Id
    @RandomId(prefix = "FP")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @Column(nullable = false, length = RandomIdGenerator.LENGTH)
    private String userId;

    @Column(length = RandomIdGenerator.LENGTH)
    private String playerId;

    @Column(nullable = false, updatable = false)
    private Instant pickedAt;

    protected FavoritePick() { }

    public FavoritePick(String userId, String playerId, Instant pickedAt) {
        this.userId = userId;
        this.playerId = playerId;
        this.pickedAt = pickedAt;
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getPlayerId() { return playerId; }
    public Instant getPickedAt() { return pickedAt; }
}
