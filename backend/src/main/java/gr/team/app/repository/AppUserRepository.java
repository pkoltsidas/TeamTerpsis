package gr.team.app.repository;

import gr.team.app.model.AppUser;
import gr.team.app.enums.Role;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, String> {

    Optional<AppUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRole(Role role);

    boolean existsByMemberCode(String memberCode);

    List<AppUser> findByMemberCodeIsNull();

    List<AppUser> findAllByOrderByCreatedAtDesc();

    /** Κλειδώνει τον χρήστη: οι πόντοι του δεν ξοδεύονται δύο φορές από ταυτόχρονα αιτήματα. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AppUser u where u.id = :id")
    Optional<AppUser> lockById(String id);
}
