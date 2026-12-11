package gr.team.app.repository;

import gr.team.app.model.TeamProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamProfileRepository extends JpaRepository<TeamProfile, Long> { }
