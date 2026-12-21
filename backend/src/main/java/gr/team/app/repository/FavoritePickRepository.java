package gr.team.app.repository;

import gr.team.app.model.FavoritePick;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface FavoritePickRepository extends JpaRepository<FavoritePick, String> {

    /** Ο τρέχων αγαπημένος: η πιο πρόσφατη επιλογή. */
    Optional<FavoritePick> findFirstByUserIdOrderByPickedAtDesc(String userId);

    /** Όσοι είχαν αυτόν τον παίκτη αγαπημένο τη στιγμή {@code at} (η τελευταία τους επιλογή πριν από αυτήν). */
    @Query("""
            select f.userId from FavoritePick f
            where f.playerId = :playerId and f.pickedAt < :at
              and f.pickedAt = (select max(g.pickedAt) from FavoritePick g where g.userId = f.userId and g.pickedAt < :at)
            """)
    List<String> fansAt(String playerId, Instant at);

    /** Η τελευταία επιλογή κάθε χρήστη: [userId, playerId] (playerId null = χωρίς αγαπημένο). */
    @Query("""
            select f.userId, f.playerId from FavoritePick f
            where f.pickedAt = (select max(g.pickedAt) from FavoritePick g where g.userId = f.userId)
            """)
    List<Object[]> currentPerUser();

    @Modifying
    @Query("delete from FavoritePick f where f.userId = :userId")
    void deleteByUserId(String userId);
}
