package gr.team.app.repository;

import gr.team.app.model.Redemption;
import gr.team.app.model.RedemptionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface RedemptionRepository extends JpaRepository<Redemption, String> {

    /** Κλειδώνει το αίτημα: δύο admins (ή admin και χρήστης που ακυρώνει) δεν το διεκπεραιώνουν ταυτόχρονα. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Redemption r where r.id = :id")
    Optional<Redemption> lockById(String id);

    List<Redemption> findByUserIdOrderByRequestedAtDesc(String userId);

    List<Redemption> findByStatusOrderByRequestedAtAsc(RedemptionStatus status);

    List<Redemption> findByStatusNotOrderByResolvedAtDesc(RedemptionStatus status, Pageable page);

    /** Οι δεσμευμένοι πόντοι: όσα έχει ζητήσει και δεν έχουν διεκπεραιωθεί. */
    @Query("select coalesce(sum(r.costPoints), 0) from Redemption r where r.userId = :userId and r.status = gr.team.app.model.RedemptionStatus.PENDING")
    int pendingPoints(String userId);

    @Query("select r.userId, sum(r.costPoints) from Redemption r where r.status = gr.team.app.model.RedemptionStatus.PENDING group by r.userId")
    List<Object[]> pendingPerUser();

    long countByStatus(RedemptionStatus status);

    boolean existsByRewardIdAndStatus(String rewardId, RedemptionStatus status);

    @Modifying
    @Query("delete from Redemption r where r.userId = :userId")
    void deleteByUserId(String userId);
}
