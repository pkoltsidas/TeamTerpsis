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
import gr.team.app.enums.MatchStatus;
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
    private final RewardService rewards;

    public LeagueService(TeamRepository teams, MatchRepository matches, StandingsService standings, RewardService rewards) {
        this.teams = teams;
        this.matches = matches;
        this.standings = standings;
        this.rewards = rewards;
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
        List<Team> all = teams.findAllByOrderByNameAsc();
        return byRound.entrySet().stream().map(e -> roundResponse(e.getKey(), e.getValue(), all)).toList();
    }

    /** Μόνο οι αριθμοί των αγωνιστικών και πόσοι αγώνες έχουν σκορ (χωρίς τους αγώνες). */
    public List<RoundSummary> roundSummaries() {
        return matches.countByRound(MatchStatus.FINISHED).stream()
                .map(r -> new RoundSummary(((Number) r[0]).intValue(), ((Number) r[2]).intValue(), ((Number) r[1]).intValue()))
                .toList();
    }

    /** Οι αγώνες μίας αγωνιστικής (κενή λίστα αν δεν έχει ακόμα αγώνες). */
    public RoundResponse round(int round) {
        return roundResponse(round, matches.findByRoundOrderByKickoffAsc(round), teams.findAllByOrderByNameAsc());
    }

    private static RoundResponse roundResponse(int round, List<Match> list, List<Team> all) {
        int finished = (int) list.stream().filter(m -> m.getStatus() == MatchStatus.FINISHED).count();
        int max = all.size() / 2;
        TeamResponse bye = null;
        if (all.size() % 2 == 1 && list.size() >= max) {
            bye = all.stream().filter(t -> list.stream().noneMatch(m -> m.involves(t)))
                    .findFirst().map(TeamResponse::from).orElse(null);
        }
        return new RoundResponse(round, finished, list.size(), max, bye, list.stream().map(MatchResponse::from).toList());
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
        checkRound(m);
        return MatchResponse.from(matches.save(m));
    }

    @Transactional
    @EvictLeagueCaches
    public MatchResponse updateMatch(String id, MatchRequest req) {
        Match m = match(id);
        // Τα γεγονότα και η σύνθεση ανήκουν στις ομάδες του αγώνα: με άλλες ομάδες θα έμεναν ορφανά.
        // Ημερομηνία, γήπεδο και αγωνιστική αλλάζουν πάντα.
        boolean teamsChange = !m.getHomeTeam().getId().equals(req.homeTeamId()) || !m.getAwayTeam().getId().equals(req.awayTeamId());
        if (teamsChange && (!m.getEvents().isEmpty() || !m.getLineup().isEmpty())) {
            throw new ConflictException("Ο αγώνας έχει ήδη γεγονότα ή σύνθεση: σβήσε τα πρώτα για να αλλάξεις ομάδες.");
        }
        m.setHomeTeam(team(req.homeTeamId()));
        m.setAwayTeam(team(req.awayTeamId()));
        checkDifferentTeams(m);
        m.setKickoff(req.kickoff());
        m.setVenue(req.venue());
        m.setRound(req.round());
        checkRound(m);
        rewards.syncCleanSheet(m); // άλλαξε η ώρα: μετράει ο αγαπημένος της νέας σέντρας
        return MatchResponse.from(m);
    }

    /** Ο admin περνάει σκορ → η βαθμολογία αλλάζει αυτόματα (υπολογίζεται κάθε φορά). */
    @Transactional
    @EvictLeagueCaches
    public MatchResponse recordResult(String id, ResultRequest req) {
        Match m = match(id);
        m.recordResult(req.homeScore(), req.awayScore());
        rewards.syncCleanSheet(m);
        return MatchResponse.from(m);
    }

    /** Αναβολή, ή ακύρωση αποτελέσματος (επιστρέφει σε προγραμματισμένο). */
    @Transactional
    @EvictLeagueCaches
    public MatchResponse changeStatus(String id, MatchStatus status) {
        Match m = match(id);
        m.clearResult(status);
        rewards.syncCleanSheet(m); // χωρίς σκορ δεν υπάρχει ανέπαφη εστία
        return MatchResponse.from(m);
    }

    @Transactional
    @EvictLeagueCaches
    public void deleteMatch(String id) {
        matches.delete(match(id));
        rewards.revokeMatch(id); // φεύγουν και οι πόντοι από τα γκολ του
    }

    // ---------- Βοηθητικά ----------

    private Team team(String id) {
        return teams.findById(id).orElseThrow(() -> new NotFoundException("Η ομάδα " + id + " δεν βρέθηκε"));
    }

    private Match match(String id) {
        return matches.findById(id).orElseThrow(() -> new NotFoundException("Ο αγώνας " + id + " δεν βρέθηκε"));
    }

    /**
     * Μια αγωνιστική χωράει το πολύ (ομάδες / 2) αγώνες και κάθε ομάδα παίζει μία φορά σε αυτήν.
     * Με μονό αριθμό ομάδων, η ομάδα που περισσεύει έχει ρεπό.
     */
    private void checkRound(Match m) {
        List<Match> others = matches.findByRoundOrderByKickoffAsc(m.getRound()).stream()
                .filter(o -> m.getId() == null || !o.getId().equals(m.getId()))
                .toList();
        for (Team t : List.of(m.getHomeTeam(), m.getAwayTeam())) {
            if (others.stream().anyMatch(o -> o.involves(t))) {
                throw new ConflictException("Η ομάδα " + t.getName() + " έχει ήδη αγώνα στην " + m.getRound() + "η αγωνιστική");
            }
        }
        long teamCount = teams.count();
        long max = teamCount / 2;
        if (others.size() >= max) {
            throw new ConflictException("Η " + m.getRound() + "η αγωνιστική έχει ήδη " + others.size()
                    + (others.size() == 1 ? " αγώνα" : " αγώνες") + ": με " + teamCount + " ομάδες χωράνε το πολύ " + max
                    + " ανά αγωνιστική" + (teamCount % 2 == 1 ? " (η ομάδα που περισσεύει έχει ρεπό)" : ""));
        }
    }

    private static void checkDifferentTeams(Match m) {
        if (m.getHomeTeam().getId().equals(m.getAwayTeam().getId())) {
            throw new IllegalArgumentException("Γηπεδούχος και φιλοξενούμενος πρέπει να είναι διαφορετικές ομάδες");
        }
    }
}
