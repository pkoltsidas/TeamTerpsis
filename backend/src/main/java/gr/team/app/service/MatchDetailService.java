package gr.team.app.service;

import org.springframework.cache.annotation.Cacheable;
import gr.team.app.config.EvictLeagueCaches;
import gr.team.app.config.CacheConfig;
import gr.team.app.dto.LeagueDtos.MatchResponse;
import gr.team.app.dto.MatchDetailDtos.EventRequest;
import gr.team.app.dto.MatchDetailDtos.EventResponse;
import gr.team.app.dto.MatchDetailDtos.LineupPlayer;
import gr.team.app.dto.MatchDetailDtos.LineupRequest;
import gr.team.app.dto.MatchDetailDtos.LineupSlot;
import gr.team.app.dto.MatchDetailDtos.MatchDetails;
import gr.team.app.exception.NotFoundException;
import gr.team.app.enums.*;
import gr.team.app.model.*;
import gr.team.app.repository.MatchRepository;
import gr.team.app.repository.PlayerRepository;
import gr.team.app.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** Λεπτομέρειες αγώνα: γκολ, κάρτες, αλλαγές και η δική μας σύνθεση. */
@Service
@Transactional(readOnly = true)
public class MatchDetailService {

    private static final Comparator<LineupEntry> LINEUP_ORDER = Comparator
            .comparing((LineupEntry l) -> l.getPlayer().getPosition())
            .thenComparing(LineupEntry::getNumber, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(l -> l.getPlayer().getLastName());

    private final MatchRepository matches;
    private final TeamRepository teams;
    private final PlayerRepository players;
    private final RewardService rewards;

    public MatchDetailService(MatchRepository matches, TeamRepository teams, PlayerRepository players, RewardService rewards) {
        this.matches = matches;
        this.teams = teams;
        this.players = players;
        this.rewards = rewards;
    }

    @Cacheable(cacheNames = CacheConfig.MATCH_DETAILS, key = "#matchId")
    public MatchDetails details(String matchId) {
        return toDetails(match(matchId));
    }

    /** Γκολ, κάρτες, αλλαγές: μόνο σε αγώνες της ομάδας μας. */
    @Transactional
    @EvictLeagueCaches
    public MatchDetails addEvent(String matchId, EventRequest req) {
        Match m = ourMatch(matchId);
        Team team = eventTeam(m, req);
        validate(m, req, team, null);

        MatchEvent e = new MatchEvent(m, req.type(), req.minute(), team);
        e.setPlayer(rosterPlayer(m, req.playerId()), clean(req.playerName()));
        e.setOtherPlayer(rosterPlayer(m, req.otherPlayerId()), clean(req.otherPlayerName()));

        m.getEvents().add(e);
        m.getEvents().sort(Comparator.comparingInt(MatchEvent::getMinute));
        matches.flush(); // για να πάρει id το νέο γεγονός πριν το επιστρέψουμε
        rewards.onEventAdded(m, e); // πόντοι σε όσους έχουν αγαπημένο τον σκόρερ / τον παίκτη της ασίστ / τον τερματοφύλακα
        if (e.getType() == MatchEventType.SUBSTITUTION) rewards.syncCleanSheet(m); // μπήκε τερματοφύλακας;
        return toDetails(m);
    }

    /**
     * Διόρθωση γεγονότος (τύπος, λεπτό, ομάδα, παίκτες). Κρατάει το ίδιο id· οι πόντοι που είχε δώσει
     * αφαιρούνται και ξαναδίνονται με βάση τα νέα στοιχεία.
     */
    @Transactional
    @EvictLeagueCaches
    public MatchDetails updateEvent(String matchId, String eventId, EventRequest req) {
        Match m = ourMatch(matchId);
        MatchEvent e = m.getEvents().stream().filter(ev -> Objects.equals(ev.getId(), eventId)).findFirst()
                .orElseThrow(() -> new NotFoundException("Το γεγονός " + eventId + " δεν βρέθηκε σε αυτόν τον αγώνα"));
        Team team = eventTeam(m, req);
        validate(m, req, team, e);

        e.update(req.type(), req.minute(), team);
        e.setPlayer(rosterPlayer(m, req.playerId()), clean(req.playerName()));
        e.setOtherPlayer(rosterPlayer(m, req.otherPlayerId()), clean(req.otherPlayerName()));
        m.getEvents().sort(Comparator.comparingInt(MatchEvent::getMinute));
        matches.flush();

        rewards.revokeEvent(e.getId());
        rewards.onEventAdded(m, e);
        rewards.syncCleanSheet(m);
        return toDetails(m);
    }

    @Transactional
    @EvictLeagueCaches
    public MatchDetails deleteEvent(String matchId, String eventId) {
        Match m = ourMatch(matchId);
        boolean removed = m.getEvents().removeIf(e -> Objects.equals(e.getId(), eventId));
        if (!removed) throw new NotFoundException("Το γεγονός " + eventId + " δεν βρέθηκε σε αυτόν τον αγώνα");
        rewards.revokeEvent(eventId);
        rewards.syncCleanSheet(m);
        return toDetails(m);
    }

    /** Αντικαθιστά όλη τη σύνθεση. Κενές λίστες = σβήσιμο σύνθεσης. */
    @Transactional
    @EvictLeagueCaches
    public MatchDetails saveLineup(String matchId, LineupRequest req) {
        Match m = ourMatch(matchId);
        Set<String> seenPlayers = new HashSet<>();
        Map<Integer, String> seenNumbers = new HashMap<>();
        for (LineupSlot s : concat(req.starters(), req.bench())) {
            if (!seenPlayers.add(s.playerId())) {
                throw new IllegalArgumentException("Ο παίκτης " + player(s.playerId()).getFullName() + " υπάρχει δύο φορές στη σύνθεση");
            }
            String previous = seenNumbers.putIfAbsent(s.number(), s.playerId());
            if (previous != null) {
                throw new IllegalArgumentException("Το νούμερο " + s.number() + " το έχουν δύο παίκτες: "
                        + player(previous).getFullName() + " και " + player(s.playerId()).getFullName());
            }
        }

        m.getLineup().clear();
        matches.flush(); // πρώτα φεύγουν οι παλιές γραμμές, για τα unique (match, player) και (match, number)
        for (LineupSlot s : req.starters()) m.getLineup().add(new LineupEntry(m, player(s.playerId()), true, s.number()));
        for (LineupSlot s : req.bench()) m.getLineup().add(new LineupEntry(m, player(s.playerId()), false, s.number()));
        matches.flush();
        rewards.syncCleanSheet(m); // ο βασικός τερματοφύλακας παίρνει τους πόντους της ανέπαφης εστίας
        return toDetails(m);
    }

    // ---------- Βοηθητικά ----------

    private Team eventTeam(Match m, EventRequest req) {
        Team team = teams.findById(req.teamId())
                .orElseThrow(() -> new NotFoundException("Η ομάδα " + req.teamId() + " δεν βρέθηκε"));
        if (!m.involves(team)) {
            throw new IllegalArgumentException("Η ομάδα δεν παίζει σε αυτόν τον αγώνα");
        }
        return team;
    }

    /** Έλεγχοι γεγονότος. editing: το γεγονός που διορθώνεται (δεν μετράει στα ήδη καταχωρισμένα γκολ), αλλιώς null. */
    private static void validate(Match m, EventRequest req, Team team, MatchEvent editing) {
        boolean hasPlayer = req.playerId() != null || clean(req.playerName()) != null;
        boolean hasOther = req.otherPlayerId() != null || clean(req.otherPlayerName()) != null;
        switch (req.type()) {
            case SUBSTITUTION -> {
                if (!hasPlayer || !hasOther) throw new IllegalArgumentException("Στην αλλαγή χρειάζεται ποιος μπαίνει και ποιος βγαίνει");
                if (req.playerId() != null && req.playerId().equals(req.otherPlayerId()))
                    throw new IllegalArgumentException("Ο ίδιος παίκτης δεν μπορεί να μπαίνει και να βγαίνει");
            }
            case YELLOW_CARD, RED_CARD -> {
                if (!hasPlayer) throw new IllegalArgumentException("Διάλεξε τον παίκτη που πήρε την κάρτα");
                if (hasOther) throw new IllegalArgumentException("Η κάρτα έχει μόνο έναν παίκτη");
            }
            case PENALTY_SAVED -> {
                if (!hasPlayer) throw new IllegalArgumentException("Διάλεξε τον τερματοφύλακα που απέκρουσε το πέναλτι");
                if (hasOther) throw new IllegalArgumentException("Η απόκρουση πέναλτι έχει μόνο έναν παίκτη");
            }
            case OWN_GOAL -> {
                if (hasOther) throw new IllegalArgumentException("Το αυτογκόλ δεν έχει ασίστ");
            }
            default -> { } // γκολ: ο σκόρερ μπορεί να είναι άγνωστος, η ασίστ προαιρετική
        }
        if (req.type().isGoal()) {
            boolean alreadyCounted = editing != null && editing.getType().isGoal()
                    && editing.getTeam().getId().equals(team.getId());
            checkGoalFitsScore(m, team, alreadyCounted ? 1 : 0);
        }
    }

    /** Τα γκολ ελέγχονται με το τελικό σκορ: δεν μπαίνει γκολ που το ξεπερνά. */
    private static void checkGoalFitsScore(Match m, Team team, int ownSlot) {
        if (m.getStatus() != MatchStatus.FINISHED) {
            throw new IllegalArgumentException("Πέρασε πρώτα το τελικό σκορ του αγώνα: τα γκολ ελέγχονται με βάση αυτό");
        }
        int score = m.scoreOf(team);
        int recorded = m.goalsRecordedFor(team) - ownSlot;
        if (recorded >= score) {
            String already = score == 0
                    ? "η ομάδα " + team.getName() + " δεν σκόραρε"
                    : "για την ομάδα " + team.getName() + " έχουν ήδη καταχωριστεί όλα τα γκολ της (" + score + ")";
            throw new IllegalArgumentException("Το σκορ του αγώνα ήταν " + m.scoreLine() + ": " + already
                    + ". Αν το σκορ είναι λάθος, διόρθωσέ το πρώτα.");
        }
    }

    private MatchDetails toDetails(Match m) {
        List<LineupEntry> sorted = m.getLineup().stream().sorted(LINEUP_ORDER).toList();
        return new MatchDetails(
                MatchResponse.from(m),
                m.getEvents().stream().map(EventResponse::from).toList(),
                sorted.stream().filter(LineupEntry::isStarter).map(LineupPlayer::from).toList(),
                sorted.stream().filter(l -> !l.isStarter()).map(LineupPlayer::from).toList());
    }

    /** Παίκτης από το ρόστερ: μόνο σε αγώνες της ομάδας μας. */
    private Player rosterPlayer(Match m, String id) {
        if (id == null) return null;
        if (!m.involvesOurTeam()) throw new IllegalArgumentException("Παίκτες του ρόστερ μπαίνουν μόνο σε αγώνες της ομάδας μας");
        return player(id);
    }

    private Player player(String id) {
        return players.findById(id).orElseThrow(() -> new NotFoundException("Ο παίκτης " + id + " δεν βρέθηκε"));
    }

    /** Επεξεργασία (γεγονότα, σύνθεση) γίνεται μόνο σε αγώνες της ομάδας μας. */
    private Match ourMatch(String id) {
        Match m = match(id);
        if (!m.involvesOurTeam()) {
            throw new IllegalArgumentException("Γεγονότα και σύνθεση καταχωρίζονται μόνο σε αγώνες της ομάδας μας");
        }
        return m;
    }

    private Match match(String id) {
        return matches.findById(id).orElseThrow(() -> new NotFoundException("Ο αγώνας " + id + " δεν βρέθηκε"));
    }

    private static String clean(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static <T> List<T> concat(List<T> a, List<T> b) {
        List<T> all = new ArrayList<>(a);
        all.addAll(b);
        return all;
    }
}
