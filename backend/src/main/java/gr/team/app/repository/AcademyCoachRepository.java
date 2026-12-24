package gr.team.app.repository;

import gr.team.app.model.AcademyCoach;
import gr.team.app.model.AcademyGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AcademyCoachRepository extends JpaRepository<AcademyCoach, String> {

    List<AcademyCoach> findAllByOrderBySortOrderAscLastNameAscFirstNameAsc();

    List<AcademyCoach> findByGroupsContaining(AcademyGroup group);
}
