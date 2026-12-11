package gr.team.app.repository;

import gr.team.app.model.StaffMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StaffMemberRepository extends JpaRepository<StaffMember, String> {

    List<StaffMember> findByActiveTrue();
}
