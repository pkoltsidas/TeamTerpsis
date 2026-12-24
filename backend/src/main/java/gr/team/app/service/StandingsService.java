package gr.team.app.service;

import gr.team.app.dto.StandingRow;
import gr.team.app.model.Match;
import gr.team.app.enums.MatchStatus;
import gr.team.app.model.Team;

import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Βγάζει τη βαθμολογία από τους ολοκληρωμένους αγώνες.
 * Νίκη 3, ισοπαλία 1, ήττα 0. Ισοβαθμία: διαφορά τερμάτων, μετά τέρματα υπέρ, μετά όνομα.
 * (Αν ο κανονισμός της ένωσής σας λέει πρώτα ισοβαθμία στα μεταξύ τους παιχνίδια, άλλαξε τον comparator.)
 */
@Service
public class StandingsService {

    private static final int WIN = 3, DRAW = 1;

    public List<StandingRow> compute(List<Team> teams, List<Match> matches) {
        Map<String, int[]> s = new HashMap<>(); // [P, W, D, L, GF, GA, PTS]
        for (Team t : teams) s.put(t.getId(), new int[7]);

        for (Match m : matches) {
            if (m.getStatus() != MatchStatus.FINISHED) continue;
            int[] h = s.get(m.getHomeTeam().getId());
            int[] a = s.get(m.getAwayTeam().getId());
            int hg = m.getHomeScore(), ag = m.getAwayScore();

            h[0]++; a[0]++;
            h[4] += hg; h[5] += ag;
            a[4] += ag; a[5] += hg;

            if (hg > ag)      { h[1]++; a[3]++; h[6] += WIN; }
            else if (hg < ag) { a[1]++; h[3]++; a[6] += WIN; }
            else              { h[2]++; a[2]++; h[6] += DRAW; a[6] += DRAW; }
        }

        List<Team> sorted = new ArrayList<>(teams);
        sorted.sort(Comparator
                .comparingInt((Team t) -> s.get(t.getId())[6]).reversed()
                .thenComparing(Comparator.comparingInt((Team t) -> s.get(t.getId())[4] - s.get(t.getId())[5]).reversed())
                .thenComparing(Comparator.comparingInt((Team t) -> s.get(t.getId())[4]).reversed())
                .thenComparing(Team::getName));

        List<StandingRow> rows = new ArrayList<>();
        int pos = 1;
        for (Team t : sorted) {
            int[] v = s.get(t.getId());
            rows.add(new StandingRow(pos++, t.getId(), t.getName(), t.isOurTeam(),
                    v[0], v[1], v[2], v[3], v[4], v[5], v[6]));
        }
        return rows;
    }
}
