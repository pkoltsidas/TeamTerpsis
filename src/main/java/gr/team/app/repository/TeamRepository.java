package gr.team.app.repository;

import gr.team.app.model.Team;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TeamRepository extends JpaRepository<Team, String> {

    List<Team> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);
}
