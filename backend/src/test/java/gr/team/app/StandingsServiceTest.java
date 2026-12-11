package gr.team.app;

import gr.team.app.dto.StandingRow;
import gr.team.app.model.Match;
import gr.team.app.model.Team;
import gr.team.app.service.StandingsService;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StandingsServiceTest {

    @Test
    void computesPointsGoalsAndOrder() throws Exception {
        Team a = team("TM0000000001", "Εμείς", true), b = team("TM0000000002", "Ομάδα Β", false), c = team("TM0000000003", "Ομάδα Γ", false);

        Match m1 = new Match(a, b, LocalDateTime.now(), "", 1);
        m1.recordResult(2, 1);                       // Εμείς νίκη
        Match m2 = new Match(c, a, LocalDateTime.now(), "", 2);
        m2.recordResult(0, 0);                       // ισοπαλία
        Match m3 = new Match(b, c, LocalDateTime.now(), "", 3);
        m3.recordResult(3, 0);                       // Β νίκη
        Match notPlayed = new Match(a, c, LocalDateTime.now().plusDays(7), "", 4); // δεν μετράει

        List<StandingRow> rows = new StandingsService().compute(List.of(a, b, c), List.of(m1, m2, m3, notPlayed));

        assertEquals("Εμείς", rows.get(0).teamName());
        assertEquals(4, rows.get(0).points());
        assertEquals(2, rows.get(0).played());
        assertTrue(rows.get(0).ourTeam());
        assertEquals(2, rows.get(0).goalsFor());
        assertEquals(1, rows.get(0).goalsAgainst());

        assertEquals("Ομάδα Β", rows.get(1).teamName());
        assertEquals(3, rows.get(1).points());
        assertEquals(4, rows.get(1).goalsFor());
        assertEquals(2, rows.get(1).goalsAgainst());
        assertEquals(2, rows.get(1).goalDifference());

        assertEquals("Ομάδα Γ", rows.get(2).teamName());
        assertEquals(1, rows.get(2).points());
        assertEquals(3, rows.get(2).position());
        assertEquals(0, rows.get(2).goalsFor());
        assertEquals(3, rows.get(2).goalsAgainst());
    }

    @Test
    void negativeScoreIsRejected() throws Exception {
        Match m = new Match(team("TM0000000001", "Α", false), team("TM0000000002", "Β", false), LocalDateTime.now(), "", 1);
        assertThrows(IllegalArgumentException.class, () -> m.recordResult(-1, 0));
    }

    private static Team team(String id, String name, boolean ours) throws Exception {
        Team t = new Team(name, ours);
        Field f = Team.class.getDeclaredField("id");
        f.setAccessible(true);
        f.set(t, id);
        return t;
    }
}
