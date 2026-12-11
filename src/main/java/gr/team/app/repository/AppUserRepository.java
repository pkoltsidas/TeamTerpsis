package gr.team.app.repository;

import gr.team.app.model.AppUser;
import gr.team.app.model.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, String> {

    Optional<AppUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRole(Role role);

    List<AppUser> findAllByOrderByCreatedAtDesc();
}
