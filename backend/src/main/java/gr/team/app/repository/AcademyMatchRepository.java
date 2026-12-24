package gr.team.app.repository;

import gr.team.app.model.AcademyGroup;
import gr.team.app.model.AcademyMatch;
import gr.team.app.enums.MatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface AcademyMatchRepository extends JpaRepository<AcademyMatch, String> {

    /** Τα επόμενα: τα πιο κοντινά πρώτα. */
    List<AcademyMatch> findTop6ByStatusInAndGroupActiveTrueOrderByKickoffAsc(Collection<MatchStatus> statuses);

    /** Τα αποτελέσματα: τα πιο πρόσφατα πρώτα. */
    List<AcademyMatch> findTop6ByStatusAndGroupActiveTrueOrderByKickoffDesc(MatchStatus status);

    List<AcademyMatch> findByGroupActiveTrueOrderByKickoffDesc();

    List<AcademyMatch> findByGroupIdAndGroupActiveTrueOrderByKickoffDesc(String groupId);

    List<AcademyMatch> findAllByOrderByKickoffDesc();

    boolean existsByGroup(AcademyGroup group);
}
