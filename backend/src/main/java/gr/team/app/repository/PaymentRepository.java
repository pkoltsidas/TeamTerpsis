package gr.team.app.repository;

import gr.team.app.model.Payment;
import gr.team.app.model.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, String> {

    /**
     * Κλειδώνει τη γραμμή: η επιστροφή του χρήστη από τη Viva και το webhook μπορεί να έρθουν ταυτόχρονα,
     * και η ίδια πληρωμή δεν πρέπει να μετρήσει δύο φορές.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.orderCode = :orderCode")
    Optional<Payment> lockByOrderCode(Long orderCode);

    /** Κλειδώνει τη γραμμή: δύο ακυρώσεις της ίδιας πληρωμής δεν πρέπει να περάσουν και οι δύο. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> lockById(String id);

    List<Payment> findByUserIdAndStatusOrderByPaidAtDesc(String userId, PaymentStatus status);

    List<Payment> findByStatusInOrderByPaidAtDesc(Collection<PaymentStatus> statuses, Pageable page);

    @Query("select max(p.periodEnd) from Payment p where p.userId = :userId and p.status = gr.team.app.model.PaymentStatus.PAID")
    Optional<LocalDate> paidUntil(String userId);

    /** [userId, μέχρι πότε έχει πληρώσει] για όλους όσους έχουν πληρώσει έστω μία φορά. */
    @Query("select p.userId, max(p.periodEnd) from Payment p where p.status = gr.team.app.model.PaymentStatus.PAID group by p.userId")
    List<Object[]> paidUntilPerUser();
}
