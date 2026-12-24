package gr.team.app.repository;

import gr.team.app.model.Match;
import gr.team.app.enums.MatchStatus;
import gr.team.app.model.Team;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MatchRepository extends JpaRepository<Match, String> {

    List<Match> findByStatus(MatchStatus status);

    List<Match> findAllByOrderByKickoffAsc();

    /** Όμιλος: αγώνες που δεν έχουν ολοκληρωθεί, από τον πιο κοντινό. */
    List<Match> findByStatusNotOrderByKickoffAsc(MatchStatus status);

    /** Όμιλος: ολοκληρωμένοι αγώνες, από τον πιο πρόσφατο. */
    List<Match> findByStatusOrderByKickoffDesc(MatchStatus status);

    /** Οι αγώνες μιας αγωνιστικής, κατά ώρα έναρξης. */
    List<Match> findByRoundOrderByKickoffAsc(Integer round);

    /** Ανά αγωνιστική: [αγωνιστική, σύνολο αγώνων, αγώνες με σκορ], χωρίς να φορτώνονται οι αγώνες. */
    @Query("""
            select m.round, count(m), sum(case when m.status = :finished then 1 else 0 end)
            from Match m
            group by m.round
            order by m.round
            """)
    List<Object[]> countByRound(@Param("finished") MatchStatus finished);

    boolean existsByHomeTeamOrAwayTeam(Team homeTeam, Team awayTeam);

    /** Οι δικοί μας αγώνες που δεν έχουν ολοκληρωθεί, από τον πιο κοντινό. */
    @Query("""
            select m from Match m
            where m.status <> :finished
              and (m.homeTeam.ourTeam = true or m.awayTeam.ourTeam = true)
            order by m.kickoff asc
            """)
    List<Match> findOurUpcoming(@Param("finished") MatchStatus finished);

    /** Οι δικοί μας ολοκληρωμένοι αγώνες, από τον πιο πρόσφατο. */
    @Query("""
            select m from Match m
            where m.status = :finished
              and (m.homeTeam.ourTeam = true or m.awayTeam.ourTeam = true)
            order by m.kickoff desc
            """)
    List<Match> findOurResults(@Param("finished") MatchStatus finished);
}
