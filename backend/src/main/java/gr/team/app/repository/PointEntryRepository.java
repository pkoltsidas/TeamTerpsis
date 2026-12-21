package gr.team.app.repository;

import gr.team.app.model.PointEntry;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface PointEntryRepository extends JpaRepository<PointEntry, String> {

    @Query("select coalesce(sum(e.points), 0) from PointEntry e where e.userId = :userId")
    int balance(String userId);

    /** [userId, υπόλοιπο] για όσους έχουν έστω μία κίνηση. */
    @Query("select e.userId, sum(e.points) from PointEntry e group by e.userId")
    List<Object[]> balancePerUser();

    List<PointEntry> findByUserIdOrderByCreatedAtDesc(String userId, Pageable page);

    boolean existsByPaymentId(String paymentId);

    /** Πόσους πόντους έχει δώσει (μείον όσους έχει πάρει πίσω) μια πληρωμή. */
    @Query("select coalesce(sum(e.points), 0) from PointEntry e where e.paymentId = :paymentId")
    int pointsForPayment(String paymentId);

    @Modifying
    @Query("delete from PointEntry e where e.eventId = :eventId")
    int deleteByEventId(String eventId);

    @Modifying
    @Query("delete from PointEntry e where e.matchId = :matchId")
    int deleteByMatchId(String matchId);

    @Modifying
    @Query("delete from PointEntry e where e.matchId = :matchId and e.reason = :reason")
    int deleteByMatchIdAndReason(String matchId, gr.team.app.model.PointReason reason);

    @Modifying
    @Query("delete from PointEntry e where e.userId = :userId")
    void deleteByUserId(String userId);
}
