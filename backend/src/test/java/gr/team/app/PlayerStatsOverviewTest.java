package gr.team.app;

import gr.team.app.enums.MatchStatus;
import gr.team.app.dto.PlayerStatsDtos.PlayerStats;
import gr.team.app.dto.PlayerStatsDtos.StatsOverview;
import gr.team.app.dto.PlayerStatsDtos.TeamGoalStats;
import gr.team.app.enums.*;
import gr.team.app.model.*;
import gr.team.app.repository.MatchRepository;
import gr.team.app.repository.PlayerRepository;
import gr.team.app.service.PlayerStatsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Η σύνοψη στατιστικών (γκολ ομάδας ανά ημίχρονο, κάθε πόσα λεπτά γκολ, πρώτοι παίκτες),
 * χωρίς βάση: οι αγώνες φτιάχνονται στη μνήμη και τα repositories είναι mocks.
 */
class PlayerStatsOverviewTest {

    private final MatchRepository matchRepo = mock(MatchRepository.class);
    private final PlayerRepository playerRepo = mock(PlayerRepository.class);
    private final PlayerStatsService service = new PlayerStatsService(matchRepo, playerRepo, 90);

    private final List<Match> finished = new ArrayList<>();
    private final List<Player> roster = new ArrayList<>();
    private Team us, them;
    private int ids;

    @BeforeEach
    void setUp() throws Exception {
        us = withId(new Team("Τερψιθέα", true), "TM");
        them = withId(new Team("Αντίπαλος", false), "TM");
        when(matchRepo.findOurResults(MatchStatus.FINISHED)).thenReturn(finished);
        when(playerRepo.findAll()).thenReturn(roster);
    }

    @Test
    void noMatchesGivesZerosNullsAndEmptyLeaders() throws Exception {
        player("Άλφα");   // ενεργός χωρίς συμμετοχές

        StatsOverview o = service.overview();

        TeamGoalStats t = o.team();
        assertEquals(0, t.matches());
        assertEquals(0, t.minutesPlayed());
        assertEquals(0, t.goalsFor());
        assertNull(t.minutesPerGoal());
        assertNull(t.minutesPerGoalConceded());
        assertTrue(o.leaders().minutes().isEmpty());
        assertTrue(o.leaders().goals().isEmpty());
        assertTrue(o.leaders().cards().isEmpty());
    }

    @Test
    void goalsAreSplitByHalfWith45InTheFirst() throws Exception {
        Player a = player("Άλφα");
        Match m = match(us, them, 3, 2);
        goal(m, us, 45, a);        // Α' ημίχρονο (όριο)
        goal(m, us, 46, a);        // Β' ημίχρονο
        ownGoal(m, us, 30);        // αυτογκόλ αντιπάλου υπέρ μας: Α'
        goal(m, them, 1, null);
        goal(m, them, 90, null);

        TeamGoalStats t = service.overview().team();

        assertEquals(2, t.goalsForFirstHalf());
        assertEquals(1, t.goalsForSecondHalf());
        assertEquals(1, t.goalsAgainstFirstHalf());
        assertEquals(1, t.goalsAgainstSecondHalf());
        assertEquals(3, t.goalsFor());
        assertEquals(2, t.goalsAgainst());
        assertEquals(30, t.minutesPerGoal());          // 90 / 3
        assertEquals(45, t.minutesPerGoalConceded());  // 90 / 2
    }

    @Test
    void ownGoalDoesNotCountForOurPlayer() throws Exception {
        Player a = player("Άλφα");
        Match m = match(us, them, 2, 0);
        goal(m, us, 10, a);
        ownGoal(m, us, 20);

        StatsOverview o = service.overview();

        assertEquals(1, o.leaders().goals().size());
        assertEquals(1, o.leaders().goals().get(0).goals());
    }

    @Test
    void totalsComeFromScoresEvenWithoutEvents() throws Exception {
        match(them, us, 0, 2);   // εκτός έδρας, μόνο σκορ
        match(us, them, 1, 1);

        TeamGoalStats t = service.overview().team();

        assertEquals(2, t.matches());
        assertEquals(180, t.minutesPlayed());
        assertEquals(3, t.goalsFor());
        assertEquals(1, t.goalsAgainst());
        assertEquals(60, t.minutesPerGoal());
        assertEquals(180, t.minutesPerGoalConceded());
        // χωρίς γεγονότα δεν ξέρουμε ημίχρονα
        assertEquals(0, t.goalsForFirstHalf() + t.goalsForSecondHalf());
    }

    @Test
    void minutesPerGoalIsRounded() throws Exception {
        match(us, them, 4, 0);   // 90 / 4 = 22.5 → 23

        assertEquals(23, service.overview().team().minutesPerGoal());
    }

    @Test
    void leadersAreTopFiveWithValueAboveZero() throws Exception {
        Player idle = player("Ωμέγα");   // ενεργός, χωρίς συμμετοχή: δεν μπαίνει πουθενά
        List<Player> p = new ArrayList<>();
        for (int i = 1; i <= 7; i++) p.add(player("Παίκτης " + i));

        Match m = match(us, them, 9, 0);
        goal(m, us, 5, p.get(0));
        goal(m, us, 6, p.get(0));
        goal(m, us, 7, p.get(0));
        goal(m, us, 8, p.get(1));
        goal(m, us, 9, p.get(1));
        for (int i = 2; i < 6; i++) goal(m, us, 10 + i, p.get(i));
        // αλλαγή στο 60': μπαίνει ο 7, βγαίνει ο 6 → 6: 60', 7: 30'
        sub(m, 60, p.get(6), p.get(5));
        card(m, MatchEventType.YELLOW_CARD, 20, p.get(0));
        card(m, MatchEventType.RED_CARD, 25, p.get(1));
        card(m, MatchEventType.YELLOW_CARD, 30, p.get(2));
        card(m, MatchEventType.YELLOW_CARD, 70, p.get(2));

        StatsOverview o = service.overview();

        // Σκόρερ: 3, 2, μετά οι 1-γκολ με λιγότερα λεπτά πρώτα (ο 6 έπαιξε 60')
        List<String> scorers = names(o.leaders().goals());
        assertEquals(5, scorers.size());
        assertEquals(List.of("Παίκτης 1", "Παίκτης 2", "Παίκτης 6", "Παίκτης 3", "Παίκτης 4"), scorers);

        // Κάρτες: 2 κίτρινες > 1 κόκκινη > 1 κίτρινη
        assertEquals(List.of("Παίκτης 3", "Παίκτης 2", "Παίκτης 1"), names(o.leaders().cards()));

        // Λεπτά: 1, 3, 4, 5 έπαιξαν 90', ο 6 60' · εκτός: 7 (30'), 2 (αποβολή στο 25'), Ωμέγα (0')
        List<PlayerStats> minutes = o.leaders().minutes();
        assertEquals(List.of("Παίκτης 1", "Παίκτης 3", "Παίκτης 4", "Παίκτης 5", "Παίκτης 6"), names(minutes));
        assertEquals(List.of(90, 90, 90, 90, 60), minutes.stream().map(PlayerStats::minutes).toList());

        assertEquals("Ωμέγα Τ", idle.getFullName());
        assertFalse(names(o.leaders().minutes()).contains("Ωμέγα"));
    }

    // ---------- Βοηθητικά ----------

    private Match match(Team home, Team away, int hs, int as) throws Exception {
        Match m = withId(new Match(home, away, LocalDateTime.now(), "", 1), "MA");
        m.recordResult(hs, as);
        finished.add(m);
        return m;
    }

    private Player player(String name) throws Exception {
        Player p = withId(new Player(name, "Τ", null, Position.FORWARD), "PL");
        roster.add(p);
        return p;
    }

    private void goal(Match m, Team team, int minute, Player scorer) {
        MatchEvent e = new MatchEvent(m, MatchEventType.GOAL, minute, team);
        e.setPlayer(scorer, scorer == null ? "Αντίπαλος παίκτης" : null);
        m.getEvents().add(e);
    }

    private void ownGoal(Match m, Team benefiting, int minute) {
        MatchEvent e = new MatchEvent(m, MatchEventType.OWN_GOAL, minute, benefiting);
        e.setPlayer(null, "Αμυντικός αντιπάλου");
        m.getEvents().add(e);
    }

    private void card(Match m, MatchEventType type, int minute, Player p) {
        MatchEvent e = new MatchEvent(m, type, minute, us);
        e.setPlayer(p, null);
        m.getEvents().add(e);
    }

    private void sub(Match m, int minute, Player in, Player out) {
        MatchEvent e = new MatchEvent(m, MatchEventType.SUBSTITUTION, minute, us);
        e.setPlayer(in, null);
        e.setOtherPlayer(out, null);
        m.getEvents().add(e);
    }

    private static List<String> names(List<PlayerStats> list) {
        return list.stream().map(s -> s.fullName().replace(" Τ", "")).toList();
    }

    private <T> T withId(T entity, String prefix) throws Exception {
        Field f = entity.getClass().getDeclaredField("id");
        f.setAccessible(true);
        f.set(entity, prefix + String.format("%010d", ++ids));
        return entity;
    }
}
