package gr.team.app.service;

import gr.team.app.enums.MatchStatus;
import org.springframework.cache.annotation.Cacheable;
import gr.team.app.config.CacheConfig;
import gr.team.app.dto.LeagueDtos.MatchResponse;
import gr.team.app.dto.PlayerDtos.PlayerResponse;
import gr.team.app.dto.PlayerStatsDtos.PlayerMatchLine;
import gr.team.app.dto.PlayerStatsDtos.PlayerProfile;
import gr.team.app.dto.PlayerStatsDtos.Leaders;
import gr.team.app.dto.PlayerStatsDtos.PlayerStats;
import gr.team.app.dto.PlayerStatsDtos.StatsOverview;
import gr.team.app.dto.PlayerStatsDtos.TeamGoalStats;
import gr.team.app.exception.NotFoundException;
import gr.team.app.enums.*;
import gr.team.app.model.*;
import gr.team.app.repository.MatchRepository;
import gr.team.app.repository.PlayerRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Στατιστικά παικτών από τους ολοκληρωμένους αγώνες της ομάδας μας.
 * Δεν αποθηκεύονται: υπολογίζονται κάθε φορά από συνθέσεις και γεγονότα, οπότε
 * μια διόρθωση στα γεγονότα ενός αγώνα φαίνεται αμέσως.
 *
 * Λεπτά συμμετοχής: για ΚΑΘΕ παίκτη που αγωνίστηκε, βασικό ή αλλαγή.
 *  - μπήκε με αλλαγή: από το λεπτό της αλλαγής
 *  - βασικός στη σύνθεση: από το 0'
 *  - δεν είναι στη σύνθεση και δεν μπήκε με αλλαγή, αλλά έχει γκολ/κάρτα/βγήκε με αλλαγή:
 *    άρα ξεκίνησε τον αγώνα → από το 0' (έτσι μετράνε λεπτά και σε αγώνες χωρίς καταχωρισμένη σύνθεση)
 *  - μέχρι το λεπτό που βγήκε με αλλαγή ή πήρε κόκκινη, αλλιώς μέχρι το τέλος (app.match.minutes, προεπιλογή 90)
 *  - στον πάγκο στη σύνθεση, με γεγονός αλλά χωρίς αλλαγή εισόδου: μετράει συμμετοχή, τα λεπτά είναι άγνωστα (0)
 */
@Service
@Transactional(readOnly = true)
public class PlayerStatsService {

    private final MatchRepository matches;
    private final PlayerRepository players;
    private final int matchMinutes;

    public PlayerStatsService(MatchRepository matches, PlayerRepository players,
                              @Value("${app.match.minutes:90}") int matchMinutes) {
        this.matches = matches;
        this.players = players;
        this.matchMinutes = matchMinutes;
    }

    /** Ο πίνακας στατιστικών: οι ενεργοί παίκτες, και όσοι ανενεργοί έχουν συμμετοχές. */
    @Cacheable(CacheConfig.PLAYER_STATS)
    public List<PlayerStats> seasonStats() {
        Map<String, List<Line>> byPlayer = linesByPlayer();
        return players.findAll().stream()
                .filter(p -> p.isActive() || byPlayer.containsKey(p.getId()))
                .map(p -> totals(p, byPlayer.getOrDefault(p.getId(), List.of())))
                .sorted(Comparator.comparingInt(PlayerStats::goals).reversed()
                        .thenComparing(Comparator.comparingInt(PlayerStats::assists).reversed())
                        .thenComparing(Comparator.comparingInt(PlayerStats::minutes).reversed())
                        .thenComparing(PlayerStats::fullName))
                .toList();
    }

    /** Πόσοι παίκτες φαίνονται σε κάθε λίστα «πρώτων». */
    static final int LEADERS = 5;

    /** Τελευταίο λεπτό του Α' ημιχρόνου (τα γεγονότα έχουν ακέραιο λεπτό, χωρίς καθυστερήσεις). */
    static final int HALF_TIME = 45;

    /** Σύνοψη: γκολ της ομάδας (ανά ημίχρονο, κάθε πόσα λεπτά) και οι πρώτοι σε λεπτά, γκολ, κάρτες. */
    @Cacheable(CacheConfig.STATS_OVERVIEW)
    public StatsOverview overview() {
        List<PlayerStats> all = seasonStats();
        Comparator<PlayerStats> byName = Comparator.comparing(PlayerStats::fullName);
        Leaders leaders = new Leaders(
                top(all, PlayerStats::minutes, Comparator.comparingInt(PlayerStats::appearances).reversed().thenComparing(byName)),
                top(all, PlayerStats::goals, Comparator.comparingInt(PlayerStats::minutes).thenComparing(byName)),
                top(all, s -> s.yellowCards() + s.redCards(),
                        Comparator.comparingInt(PlayerStats::redCards).reversed().thenComparing(byName)));
        return new StatsOverview(teamGoals(), leaders);
    }

    /** Οι πρώτοι LEADERS με τιμή > 0, φθίνουσα· οι ισοβαθμίες με το tieBreak. */
    private static List<PlayerStats> top(List<PlayerStats> all, ToIntFunction<PlayerStats> value,
                                         Comparator<PlayerStats> tieBreak) {
        return all.stream()
                .filter(s -> value.applyAsInt(s) > 0)
                .sorted(Comparator.comparingInt(value).reversed().thenComparing(tieBreak))
                .limit(LEADERS)
                .toList();
    }

    private TeamGoalStats teamGoals() {
        int played = 0, gf = 0, ga = 0, gf1 = 0, gf2 = 0, ga1 = 0, ga2 = 0;
        for (Match m : matches.findOurResults(MatchStatus.FINISHED)) {
            if (m.getHomeScore() == null || m.getAwayScore() == null) continue;
            boolean home = m.getHomeTeam().isOurTeam();
            played++;
            gf += home ? m.getHomeScore() : m.getAwayScore();
            ga += home ? m.getAwayScore() : m.getHomeScore();
            for (MatchEvent e : m.getEvents()) {
                if (!e.getType().isGoal()) continue;
                boolean first = e.getMinute() <= HALF_TIME;
                // η ομάδα του γεγονότος είναι αυτή που παίρνει το γκολ (και στο αυτογκόλ)
                if (e.getTeam().isOurTeam()) {
                    if (first) gf1++; else gf2++;
                } else {
                    if (first) ga1++; else ga2++;
                }
            }
        }
        int minutesPlayed = played * matchMinutes;
        return new TeamGoalStats(played, minutesPlayed, gf, ga,
                perGoal(minutesPlayed, gf), perGoal(minutesPlayed, ga), gf1, gf2, ga1, ga2);
    }

    /** Κάθε πόσα λεπτά ένα γκολ, στρογγυλεμένο· null αν δεν υπάρχουν γκολ. */
    private static Integer perGoal(int minutes, int goals) {
        return goals == 0 ? null : Math.round((float) minutes / goals);
    }

    @Cacheable(cacheNames = CacheConfig.PLAYER_PROFILE, key = "#playerId")
    public PlayerProfile profile(String playerId) {
        Player p = players.findById(playerId).orElseThrow(() -> new NotFoundException("Ο παίκτης " + playerId + " δεν βρέθηκε"));
        List<Line> lines = linesByPlayer().getOrDefault(p.getId(), List.of());
        return new PlayerProfile(
                PlayerResponse.from(p),
                totals(p, lines),
                lines.stream()
                        .map(l -> new PlayerMatchLine(MatchResponse.from(l.match), l.started, l.minutes,
                                l.goals, l.assists, l.yellow, l.red))
                        .toList());
    }

    // ---------- Υπολογισμός ----------

    /** Ένας παίκτης σε έναν αγώνα. */
    private static final class Line {
        final Match match;
        final String playerId;
        boolean started;
        boolean appeared;
        int minutes, goals, assists, yellow, red;

        Line(Match match, String playerId) {
            this.match = match;
            this.playerId = playerId;
        }
    }

    /** Για κάθε παίκτη (id), οι γραμμές του ανά αγώνα, από τον πιο πρόσφατο αγώνα. */
    private Map<String, List<Line>> linesByPlayer() {
        Map<String, List<Line>> result = new HashMap<>();
        for (Match m : matches.findOurResults(MatchStatus.FINISHED)) {
            for (Line l : linesOf(m).values()) {
                result.computeIfAbsent(l.playerId, k -> new ArrayList<>()).add(l);
            }
        }
        return result;
    }

    /** Όσοι συμμετείχαν σε έναν αγώνα (βασικοί, όσοι μπήκαν, όσοι έχουν γκολ/ασίστ/κάρτα), ανά id παίκτη. */
    private Map<String, Line> linesOf(Match m) {
        Map<String, Line> lines = new LinkedHashMap<>();
        Function<Player, Line> line = p -> lines.computeIfAbsent(p.getId(), id -> new Line(m, id));

        Set<String> bench = new HashSet<>();         // στον πάγκο σύμφωνα με τη σύνθεση
        Map<String, Integer> on = new HashMap<>();   // λεπτό που μπήκε
        Map<String, Integer> off = new HashMap<>();  // λεπτό που βγήκε

        for (LineupEntry e : m.getLineup()) {
            Line l = line.apply(e.getPlayer());
            if (e.isStarter()) {
                l.started = true;
                l.appeared = true;
                on.put(e.getPlayer().getId(), 0);
            } else {
                bench.add(e.getPlayer().getId());
            }
        }

        for (MatchEvent e : m.getEvents()) {
            int minute = Math.min(e.getMinute(), matchMinutes);
            Player p = e.getPlayer(), other = e.getOtherPlayer();
            switch (e.getType()) {
                case GOAL, PENALTY_GOAL -> {
                    if (p != null) { Line l = line.apply(p); l.goals++; l.appeared = true; }
                    if (other != null) { Line l = line.apply(other); l.assists++; l.appeared = true; }
                }
                case YELLOW_CARD -> { if (p != null) { Line l = line.apply(p); l.yellow++; l.appeared = true; } }
                case RED_CARD -> {
                    if (p != null) { Line l = line.apply(p); l.red++; l.appeared = true; off.putIfAbsent(p.getId(), minute); }
                }
                case SUBSTITUTION -> {
                    if (p != null) { line.apply(p).appeared = true; on.putIfAbsent(p.getId(), minute); }
                    if (other != null) { line.apply(other).appeared = true; off.putIfAbsent(other.getId(), minute); }
                }
                default -> { } // αυτογκόλ: δεν μετράει ως γκολ του παίκτη
            }
        }

        for (Map.Entry<String, Line> entry : lines.entrySet()) {
            String id = entry.getKey();
            Line l = entry.getValue();
            if (!l.appeared) continue;
            Integer start = on.get(id);
            if (start == null) {
                if (bench.contains(id)) continue;   // στον πάγκο χωρίς αλλαγή εισόδου: λεπτά άγνωστα
                start = 0;                          // αγωνίστηκε χωρίς να μπει με αλλαγή → ξεκίνησε βασικός
                l.started = true;
            }
            int end = off.getOrDefault(id, matchMinutes);
            l.minutes = Math.max(0, end - start);
        }
        // όσοι ήταν μόνο στον πάγκο και δεν μπήκαν δεν μετράνε συμμετοχή
        lines.values().removeIf(l -> !l.appeared);
        return lines;
    }

    private static PlayerStats totals(Player p, List<Line> lines) {
        int apps = 0, starts = 0, minutes = 0, goals = 0, assists = 0, yellow = 0, red = 0;
        for (Line l : lines) {
            apps++;
            if (l.started) starts++;
            minutes += l.minutes;
            goals += l.goals;
            assists += l.assists;
            yellow += l.yellow;
            red += l.red;
        }
        return new PlayerStats(p.getId(), p.getFullName(), p.getShirtNumber(), p.getPosition(),
                p.getPosition().getLabel(), p.getPhotoUrl(), apps, starts, minutes, goals, assists, yellow, red);
    }
}
