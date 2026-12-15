package gr.team.app.service;

import org.springframework.cache.annotation.Cacheable;
import gr.team.app.config.EvictLeagueCaches;
import gr.team.app.config.CacheConfig;
import gr.team.app.dto.LeagueDtos.MatchRequest;
import gr.team.app.dto.LeagueDtos.MatchResponse;
import gr.team.app.dto.LeagueDtos.ResultRequest;
import gr.team.app.dto.LeagueDtos.RoundResponse;
import gr.team.app.dto.LeagueDtos.RoundSummary;
import gr.team.app.dto.LeagueDtos.TeamRequest;
import gr.team.app.dto.LeagueDtos.TeamResponse;
import gr.team.app.dto.StandingRow;
import gr.team.app.exception.ConflictException;
import gr.team.app.exception.NotFoundException;
import gr.team.app.model.Match;
import gr.team.app.model.MatchStatus;
import gr.team.app.model.Team;
import gr.team.app.repository.MatchRepository;
import gr.team.app.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Ομάδες, αγώνες, αποτελέσματα και βαθμολογία. */
@Service
@Transactional(readOnly = true)
public class LeagueService {

    private final TeamRepository teams;
    private final MatchRepository matches;
    private final StandingsService standings;

    public LeagueService(TeamRepository teams, MatchRepository matches, StandingsService standings) {
        this.teams = teams;
        this.matches = matches;
        this.standings = standings;
    }

    // ---------- Βαθμολογία ----------

    @Cacheable(CacheConfig.STANDINGS)
    public List<StandingRow> standings() {
        return standings.compute(teams.findAll(), matches.findByStatus(MatchStatus.FINISHED));
    }

    // ---------- Αγώνες (ανάγνωση) ----------

    @Cacheable(cacheNames = CacheConfig.MATCHES, key = "'upcoming'")
    public List<MatchResponse> ourUpcoming() {
        return matches.findOurUpcoming(MatchStatus.FINISHED).stream().map(MatchResponse::from).toList();
    }

    @Cacheable(cacheNames = CacheConfig.MATCHES, key = "'results'")
    public List<MatchResponse> ourResults() {
        return matches.findOurResults(MatchStatus.FINISHED).stream().map(MatchResponse::from).toList();
    }

    /** Όλος ο όμιλος: πρόγραμμα (όλες οι ομάδες). */
    @Cacheable(cacheNames = CacheConfig.MATCHES, key = "'league-upcoming'")
    public List<MatchResponse> leagueUpcoming() {
        return matches.findByStatusNotOrderByKickoffAsc(MatchStatus.FINISHED).stream().map(MatchResponse::from).toList();
    }

    /** Όλος ο όμιλος: αποτελέσματα (όλες οι ομάδες), πιο πρόσφατα πρώτα. */
    @Cacheable(cacheNames = CacheConfig.MATCHES, key = "'league-results'")
    public List<MatchResponse> leagueResults() {
        return matches.findByStatusOrderByKickoffDesc(MatchStatus.FINISHED).stream().map(MatchResponse::from).toList();
    }

    @Cacheable(cacheNames = CacheConfig.MATCHES, key = "'all'")
    public List<MatchResponse> allMatches() {
        return matches.findAllByOrderByKickoffAsc().stream().map(MatchResponse::from).toList();
    }

    /** Οι αγώνες χωρισμένοι ανά αγωνιστική (1η, 2η, ...), μέσα σε κάθε μία κατά ώρα έναρξης. */
    public List<RoundResponse> rounds() {
        Map<Integer, List<Match>> byRound = new TreeMap<>();
        for (Match m : matches.findAllByOrderByKickoffAsc()) {
            byRound.computeIfAbsent(m.getRound(), r -> new ArrayList<>()).add(m);
        }
        return byRound.entrySet().stream()
                .map(e -> new RoundResponse(e.getKey(),
                        (int) e.getValue().stream().filter(m -> m.getStatus() == MatchStatus.FINISHED).count(),
                        e.getValue().size(),
                        e.getValue().stream().map(MatchResponse::from).toList()))
                .toList();
    }

    /** Μόνο οι αριθμοί των αγωνιστικών και πόσοι αγώνες έχουν σκορ (χωρίς τους αγώνες). */
    public List<RoundSummary> roundSummaries() {
        return matches.countByRound(MatchStatus.FINISHED).stream()
                .map(r -> new RoundSummary(((Number) r[0]).intValue(), ((Number) r[2]).intValue(), ((Number) r[1]).intValue()))
                .toList();
    }

    /** Οι αγώνες μίας αγωνιστικής (κενή λίστα αν δεν έχει ακόμα αγώνες). */
    public RoundResponse round(int round) {
        List<Match> list = matches.findByRoundOrderByKickoffAsc(round);
        int finished = (int) list.stream().filter(m -> m.getStatus() == MatchStatus.FINISHED).count();
        return new RoundResponse(round, finished, list.size(), list.stream().map(MatchResponse::from).toList());
    }

    // ---------- Ομάδες ----------

    @Cacheable(CacheConfig.TEAMS)
    public List<TeamResponse> allTeams() {
        return teams.findAllByOrderByNameAsc().stream().map(TeamResponse::from).toList();
    }

    @Transactional
    @EvictLeagueCaches
    public TeamResponse createTeam(TeamRequest req) {
        if (teams.existsByNameIgnoreCase(req.name().trim())) {
            throw new ConflictException("Υπάρχει ήδη ομάδα με αυτό το όνομα");
        }
        if (req.ourTeam()) clearOurTeamFlag();
        Team t = new Team(req.name().trim(), req.ourTeam());
        t.setLogoUrl(req.logoUrl());
        return TeamResponse.from(teams.save(t));
    }

    @Transactional
    @EvictLeagueCaches
    public TeamResponse updateTeam(String id, TeamRequest req) {
        Team t = team(id);
        if (!t.getName().equalsIgnoreCase(req.name().trim()) && teams.existsByNameIgnoreCase(req.name().trim())) {
            throw new ConflictException("Υπάρχει ήδη ομάδα με αυτό το όνομα");
        }
        if (req.ourTeam() && !t.isOurTeam()) clearOurTeamFlag();
        t.setName(req.name().trim());
        t.setLogoUrl(req.logoUrl());
        t.setOurTeam(req.ourTeam());
        return TeamResponse.from(t);
    }

    @Transactional
    @EvictLeagueCaches
    public void deleteTeam(String id) {
        Team t = team(id);
        if (matches.existsByHomeTeamOrAwayTeam(t, t)) {
            throw new ConflictException("Η ομάδα έχει αγώνες· σβήσε πρώτα τους αγώνες της");
        }
        teams.delete(t);
    }

    /** Μόνο μία ομάδα μπορεί να είναι «η δική μας». */
    private void clearOurTeamFlag() {
        teams.findAll().forEach(other -> other.setOurTeam(false));
    }

    // ---------- Αγώνες (admin) ----------

    @Transactional
    @EvictLeagueCaches
    public MatchResponse createMatch(MatchRequest req) {
        Match m = new Match(team(req.homeTeamId()), team(req.awayTeamId()), req.kickoff(), req.venue(), req.round());
        checkDifferentTeams(m);
        return MatchResponse.from(matches.save(m));
    }

    @Transactional
    @EvictLeagueCaches
    public MatchResponse updateMatch(String id, MatchRequest req) {
        Match m = match(id);
        m.setHomeTeam(team(req.homeTeamId()));
        m.setAwayTeam(team(req.awayTeamId()));
        checkDifferentTeams(m);
        m.setKickoff(req.kickoff());
        m.setVenue(req.venue());
        m.setRound(req.round());
        return MatchResponse.from(m);
    }

    /** Ο admin περνάει σκορ → η βαθμολογία αλλάζει αυτόματα (υπολογίζεται κάθε φορά). */
    @Transactional
    @EvictLeagueCaches
    public MatchResponse recordResult(String id, ResultRequest req) {
        Match m = match(id);
        m.recordResult(req.homeScore(), req.awayScore());
        return MatchResponse.from(m);
    }

    /** Αναβολή, ή ακύρωση αποτελέσματος (επιστρέφει σε προγραμματισμένο). */
    @Transactional
    @EvictLeagueCaches
    public MatchResponse changeStatus(String id, MatchStatus status) {
        Match m = match(id);
        m.clearResult(status);
        return MatchResponse.from(m);
    }

    @Transactional
    @EvictLeagueCaches
    public void deleteMatch(String id) {
        matches.delete(match(id));
    }

    // ---------- Βοηθητικά ----------

    private Team team(String id) {
        return teams.findById(id).orElseThrow(() -> new NotFoundException("Η ομάδα " + id + " δεν βρέθηκε"));
    }

    private Match match(String id) {
        return matches.findById(id).orElseThrow(() -> new NotFoundException("Ο αγώνας " + id + " δεν βρέθηκε"));
    }

    private static void checkDifferentTeams(Match m) {
        if (m.getHomeTeam().getId().equals(m.getAwayTeam().getId())) {
            throw new IllegalArgumentException("Γηπεδούχος και φιλοξενούμενος πρέπει να είναι διαφορετικές ομάδες");
        }
    }
}
