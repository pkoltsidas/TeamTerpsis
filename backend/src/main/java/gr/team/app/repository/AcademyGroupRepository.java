package gr.team.app.repository;

import gr.team.app.model.AcademyGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AcademyGroupRepository extends JpaRepository<AcademyGroup, String> {

    List<AcademyGroup> findAllByOrderBySortOrderAscNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, String id);
}
