package gr.team.app.service;

import gr.team.app.dto.RewardDtos.*;
import gr.team.app.exception.ConflictException;
import gr.team.app.exception.NotFoundException;
import gr.team.app.enums.*;
import gr.team.app.model.*;
import gr.team.app.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Επιβραβεύσεις μελών: κάθε χρήστης έχει ένα «πορτοφόλι» πόντων.
 * <ul>
 *   <li>Κερδίζει πόντους όταν ο αγαπημένος του παίκτης σκοράρει ή δίνει ασίστ, και αν είναι τερματοφύλακας
 *       όταν κρατά ανέπαφη την εστία ή αποκρούει πέναλτι (μετράει ο αγαπημένος της ώρας της σέντρας),
 *       καθώς και όταν πληρώνει τη συνδρομή στην ώρα της.</li>
 *   <li>Ζητά ένα δώρο από τον κατάλογο: οι πόντοι δεσμεύονται. Ο admin το παραδίδει και τότε αφαιρούνται
 *       από το πορτοφόλι (ή το απορρίπτει και αποδεσμεύονται).</li>
 * </ul>
 * Αν σβηστεί ένα γκολ ή ένας αγώνας, σβήνονται και οι πόντοι που έδωσε.
 */
@Service
@Transactional(readOnly = true)
public class RewardService {

    private static final Logger log = LoggerFactory.getLogger(RewardService.class);

    /** Οι ώρες των αγώνων είναι ώρα Ελλάδας. */
    private static final ZoneId ZONE = ZoneId.of("Europe/Athens");

    /** Πόσες κινήσεις βλέπει ο χρήστης στο ιστορικό του. */
    private static final int HISTORY = 100;
    /** Πόσα διεκπεραιωμένα αιτήματα βλέπει ο admin. */
    private static final int RECENT = 100;

    private final PointEntryRepository entries;
    private final FavoritePickRepository picks;
    private final RewardRepository rewards;
    private final RedemptionRepository redemptions;
    private final RewardSettingsRepository settings;
    private final AppUserRepository users;
    private final PlayerRepository players;

    public RewardService(PointEntryRepository entries, FavoritePickRepository picks, RewardRepository rewards,
                         RedemptionRepository redemptions, RewardSettingsRepository settings,
                         AppUserRepository users, PlayerRepository players) {
        this.entries = entries;
        this.picks = picks;
        this.rewards = rewards;
        this.redemptions = redemptions;
        this.settings = settings;
        this.users = users;
        this.players = players;
    }

    // ---------- Ο χρήστης ----------

    public MyRewards mine(String email) {
        AppUser u = user(email);
        int balance = entries.balance(u.getId());
        int reserved = redemptions.pendingPoints(u.getId());
        FavoritePlayer favorite = picks.findFirstByUserIdOrderByPickedAtDesc(u.getId())
                .filter(p -> p.getPlayerId() != null)
                .flatMap(p -> players.findById(p.getPlayerId()).map(pl -> new FavoritePlayer(pl.getId(), pl.getFullName(),
                        pl.getShirtNumber(), pl.getPhotoUrl(), pl.getPosition().getLabel(), pl.isActive(), p.getPickedAt())))
                .orElse(null);
        return new MyRewards(balance, reserved, balance - reserved, favorite, Rules.from(settings()),
                rewards.findByActiveTrueOrderByCostPointsAscNameAsc().stream().map(RewardItem::from).toList(),
                redemptions.findByUserIdOrderByRequestedAtDesc(u.getId()).stream().map(RedemptionResponse::from).toList(),
                entries.findByUserIdOrderByCreatedAtDesc(u.getId(), PageRequest.of(0, HISTORY)).stream()
                        .map(PointEntryResponse::from).toList());
    }

    /** Οι πόντοι μου και τα δώρα που μπορώ να πάρω τώρα (για το μενού και την ειδοποίηση). */
    public RewardSummary summary(String email) {
        AppUser u = user(email);
        int balance = entries.balance(u.getId());
        int available = balance - redemptions.pendingPoints(u.getId());
        List<String> affordable = rewards.findByActiveTrueOrderByCostPointsAscNameAsc().stream()
                .filter(r -> r.getCostPoints() <= available)
                .map(Reward::getId)
                .toList();
        return new RewardSummary(balance, available, affordable);
    }

    /** Νέος αγαπημένος (ή κανένας, με null). Μετράει από τον επόμενο αγώνα που θα ξεκινήσει. */
    @Transactional
    public MyRewards setFavorite(String email, String playerId) {
        AppUser u = user(email);
        String id = playerId == null || playerId.isBlank() ? null : playerId.trim();
        String current = picks.findFirstByUserIdOrderByPickedAtDesc(u.getId()).map(FavoritePick::getPlayerId).orElse(null);
        if (Objects.equals(current, id)) return mine(email);
        if (id != null) {
            Player p = players.findById(id).orElseThrow(() -> new NotFoundException("Ο παίκτης δεν βρέθηκε"));
            if (!p.isActive()) throw new IllegalArgumentException("Ο " + p.getFullName() + " δεν είναι πια στο ρόστερ");
        }
        picks.save(new FavoritePick(u.getId(), id, Instant.now()));
        return mine(email);
    }

    /** Αίτημα για ένα δώρο: δεσμεύει τους πόντους μέχρι να το διεκπεραιώσει ο admin. */
    @Transactional
    public MyRewards redeem(String email, String rewardId) {
        AppUser u = lockedUser(user(email).getId());
        Reward r = rewards.findById(rewardId).filter(Reward::isActive)
                .orElseThrow(() -> new NotFoundException("Το δώρο δεν είναι διαθέσιμο"));
        int available = entries.balance(u.getId()) - redemptions.pendingPoints(u.getId());
        if (available < r.getCostPoints()) {
            throw new IllegalArgumentException("Δεν έχεις αρκετούς πόντους: το «" + r.getName() + "» θέλει "
                    + r.getCostPoints() + ", έχεις διαθέσιμους " + Math.max(available, 0) + ".");
        }
        Redemption saved = redemptions.save(new Redemption(u, r));
        log.info("Εξαργύρωση: {} ζήτησε «{}» ({} πόντοι), αίτημα {}", u.getEmail(), r.getName(), r.getCostPoints(), saved.getId());
        return mine(email);
    }

    /** Ο χρήστης ακυρώνει δικό του αίτημα που δεν έχει δει ακόμα ο admin. */
    @Transactional
    public MyRewards cancel(String email, String redemptionId) {
        AppUser u = user(email);
        Redemption r = redemptions.lockById(redemptionId)
                .filter(x -> x.getUserId().equals(u.getId()))
                .orElseThrow(() -> new NotFoundException("Το αίτημα δεν βρέθηκε"));
        r.resolve(RedemptionStatus.CANCELLED, null);
        return mine(email);
    }

    // ---------- Αυτόματοι πόντοι ----------

    /**
     * Ένα νέο γεγονός αγώνα: αν είναι γκολ της ομάδας μας από παίκτη του ρόστερ, πόντοι σε όσους τον είχαν
     * αγαπημένο τη στιγμή της σέντρας· το ίδιο για τον παίκτη της ασίστ. Τα αυτογκόλ δεν μετράνε.
     */
    @Transactional
    public void onEventAdded(Match m, MatchEvent e) {
        if (!e.getTeam().isOurTeam()) return;
        RewardSettings s = settings();
        Instant kickoff = kickoff(m);
        if (e.getType() == MatchEventType.PENALTY_SAVED) {
            if (e.getPlayer() != null && s.getPointsPerPenaltySave() > 0) {
                award(e.getPlayer(), kickoff, s.getPointsPerPenaltySave(), PointReason.PENALTY_SAVE,
                        "Απόκρουση πέναλτι: " + e.getPlayer().getFullName() + " (" + e.getMinute() + "') · " + matchLine(m), m, e.getId());
            }
            return;
        }
        if (e.getType() != MatchEventType.GOAL && e.getType() != MatchEventType.PENALTY_GOAL) return;
        String line = m.scoreLine();
        if (e.getPlayer() != null && s.getPointsPerGoal() > 0) {
            award(e.getPlayer(), kickoff, s.getPointsPerGoal(), PointReason.GOAL,
                    "Γκολ: " + e.getPlayer().getFullName() + " (" + e.getMinute() + "') · " + line, m, e.getId());
        }
        if (e.getOtherPlayer() != null && s.getPointsPerAssist() > 0) {
            award(e.getOtherPlayer(), kickoff, s.getPointsPerAssist(), PointReason.ASSIST,
                    "Ασίστ: " + e.getOtherPlayer().getFullName() + " (" + e.getMinute() + "') · " + line, m, e.getId());
        }
    }

    /**
     * Ανέπαφη εστία: ξαναϋπολογίζεται κάθε φορά που αλλάζει κάτι που την επηρεάζει (σκορ, σύνθεση, αλλαγές).
     * Αν ο αντίπαλος δεν σκόραρε, πόντοι σε όσους είχαν αγαπημένο έναν τερματοφύλακα που αγωνίστηκε:
     * βασικός στη σύνθεση ή μπήκε με αλλαγή. Χωρίς σύνθεση δεν ξέρουμε ποιος έπαιξε, άρα δεν δίνονται πόντοι.
     */
    @Transactional
    public void syncCleanSheet(Match m) {
        if (m.getId() == null) return;
        entries.deleteByMatchIdAndReason(m.getId(), PointReason.CLEAN_SHEET);
        int points = settings().getPointsPerCleanSheet();
        if (points <= 0 || m.getStatus() != MatchStatus.FINISHED || !m.involvesOurTeam()) return;
        Team opponent = m.getHomeTeam().isOurTeam() ? m.getAwayTeam() : m.getHomeTeam();
        if (m.scoreOf(opponent) == null || m.scoreOf(opponent) != 0) return;

        LinkedHashSet<Player> keepers = new LinkedHashSet<>();
        m.getLineup().stream().filter(LineupEntry::isStarter).map(LineupEntry::getPlayer)
                .filter(p -> p.getPosition() == Position.GOALKEEPER).forEach(keepers::add);
        m.getEvents().stream()
                .filter(e -> e.getType() == MatchEventType.SUBSTITUTION && e.getTeam().isOurTeam() && e.getPlayer() != null)
                .map(MatchEvent::getPlayer)
                .filter(p -> p.getPosition() == Position.GOALKEEPER).forEach(keepers::add);
        for (Player gk : keepers) {
            award(gk, kickoff(m), points, PointReason.CLEAN_SHEET,
                    "Ανέπαφη εστία: " + gk.getFullName() + " · " + matchLine(m), m, null);
        }
    }

    private static Instant kickoff(Match m) {
        return m.getKickoff() != null ? m.getKickoff().atZone(ZONE).toInstant() : Instant.now();
    }

    /** Το σκορ αν υπάρχει, αλλιώς οι δύο ομάδες. */
    private static String matchLine(Match m) {
        return m.getStatus() == MatchStatus.FINISHED ? m.scoreLine() : m.getHomeTeam().getName() + " – " + m.getAwayTeam().getName();
    }

    private void award(Player player, Instant kickoff, int points, PointReason reason, String text, Match m, String eventId) {
        List<String> fans = picks.fansAt(player.getId(), kickoff);
        for (String userId : fans) {
            entries.save(new PointEntry(userId, points, reason, text).forEvent(m.getId(), eventId));
        }
        if (!fans.isEmpty()) log.info("Πόντοι: {} × {} σε {} φίλους του {}", reason, points, fans.size(), player.getFullName());
    }

    /** Σβήστηκε ένα γεγονός: φεύγουν και οι πόντοι που έδωσε. */
    @Transactional
    public void revokeEvent(String eventId) {
        entries.deleteByEventId(eventId);
    }

    /** Σβήστηκε ένας αγώνας: φεύγουν όλοι οι πόντοι από τα γεγονότα του. */
    @Transactional
    public void revokeMatch(String matchId) {
        entries.deleteByMatchId(matchId);
    }

    /**
     * Ολοκληρώθηκε μια πληρωμή συνδρομής. onTime: πληρώθηκε πριν λήξει η προηγούμενη (ή είναι η πρώτη).
     * Πόντοι ανά μήνα που πληρώθηκε. Μία φορά ανά πληρωμή.
     */
    @Transactional
    public void onPaymentCompleted(Payment p, boolean onTime) {
        int perMonth = settings().getPointsPerOnTimeMonth();
        if (!onTime || perMonth <= 0 || entries.existsByPaymentId(p.getId())) return;
        String months = p.getMonths() == 1 ? "1 μήνας" : p.getMonths() + " μήνες";
        entries.save(new PointEntry(p.getUserId(), perMonth * p.getMonths(), PointReason.ON_TIME_PAYMENT,
                "Συνδρομή στην ώρα της · " + months).forPayment(p.getId()));
    }

    /**
     * Ο admin ακύρωσε μια πληρωμή: αντίστροφη εγγραφή για όσους πόντους είχε δώσει, ώστε ο χρήστης να βλέπει
     * στο ιστορικό του γιατί έφυγαν. Το υπόλοιπο μπορεί να βγει αρνητικό, αν τους έχει ήδη ξοδέψει.
     * Επιστρέφει πόσοι πόντοι αφαιρέθηκαν.
     */
    @Transactional
    public int onPaymentRefunded(Payment p) {
        int given = entries.pointsForPayment(p.getId());
        if (given <= 0) return 0;
        entries.save(new PointEntry(p.getUserId(), -given, PointReason.PAYMENT_REFUNDED,
                "Ακύρωση πληρωμής συνδρομής · " + (p.getMonths() == 1 ? "1 μήνας" : p.getMonths() + " μήνες")).forPayment(p.getId()));
        log.info("Πόντοι: -{} από {} (ακύρωση πληρωμής {})", given, p.getUserEmail(), p.getId());
        return given;
    }

    /** Διαγραφή λογαριασμού: φεύγουν πόντοι, αγαπημένοι και αιτήματα. */
    @Transactional
    public void forgetUser(String userId) {
        entries.deleteByUserId(userId);
        picks.deleteByUserId(userId);
        redemptions.deleteByUserId(userId);
    }

    // ---------- Admin ----------

    public PendingCount pendingCount() {
        return new PendingCount(redemptions.countByStatus(RedemptionStatus.PENDING));
    }

    public AdminRewards overview() {
        Map<String, Integer> balances = sums(entries.balancePerUser());
        Map<String, Integer> reserved = sums(redemptions.pendingPerUser());
        Map<String, String> favorites = new HashMap<>();
        Map<String, String> names = new HashMap<>();
        for (Player p : players.findAll()) names.put(p.getId(), p.getFullName());
        for (Object[] row : picks.currentPerUser()) {
            if (row[1] != null) favorites.put((String) row[0], names.get((String) row[1]));
        }
        List<MemberPoints> members = users.findAllByOrderByCreatedAtDesc().stream()
                .filter(u -> !u.isAdmin())
                .map(u -> new MemberPoints(u.getId(), u.getFullName(), u.getEmail(),
                        balances.getOrDefault(u.getId(), 0), reserved.getOrDefault(u.getId(), 0), favorites.get(u.getId())))
                .toList();
        return new AdminRewards(Rules.from(settings()),
                rewards.findAllByOrderByCostPointsAscNameAsc().stream().map(RewardItem::from).toList(),
                redemptions.findByStatusOrderByRequestedAtAsc(RedemptionStatus.PENDING).stream().map(RedemptionResponse::from).toList(),
                redemptions.findByStatusNotOrderByResolvedAtDesc(RedemptionStatus.PENDING, PageRequest.of(0, RECENT)).stream()
                        .map(RedemptionResponse::from).toList(),
                members);
    }

    /** Νέοι πόντοι ανά ενέργεια: ισχύουν από εδώ και πέρα, όσοι έχουν ήδη δοθεί δεν αλλάζουν. */
    @Transactional
    public AdminRewards updateRules(RulesRequest req) {
        RewardSettings current = settings();
        int cleanSheet = req.pointsPerCleanSheet() != null ? req.pointsPerCleanSheet() : current.getPointsPerCleanSheet();
        int penaltySave = req.pointsPerPenaltySave() != null ? req.pointsPerPenaltySave() : current.getPointsPerPenaltySave();
        settings.findById(RewardSettings.SINGLETON_ID).ifPresentOrElse(
                s -> s.update(req.pointsPerGoal(), req.pointsPerAssist(), req.pointsPerOnTimeMonth(), cleanSheet, penaltySave),
                () -> settings.save(new RewardSettings(req.pointsPerGoal(), req.pointsPerAssist(), req.pointsPerOnTimeMonth(),
                        cleanSheet, penaltySave)));
        return overview();
    }

    @Transactional
    public AdminRewards createReward(RewardRequest req) {
        Reward r = new Reward(req.name().trim(), clean(req.description()), req.costPoints());
        if (Boolean.FALSE.equals(req.active())) r.update(r.getName(), r.getDescription(), r.getCostPoints(), false);
        rewards.save(r);
        return overview();
    }

    /** Αλλαγή δώρου: όσα αιτήματα έχουν ήδη γίνει κρατάνε το παλιό όνομα και κόστος. */
    @Transactional
    public AdminRewards updateReward(String id, RewardRequest req) {
        Reward r = reward(id);
        r.update(req.name().trim(), clean(req.description()), req.costPoints(), req.active() == null || req.active());
        return overview();
    }

    @Transactional
    public AdminRewards deleteReward(String id) {
        Reward r = reward(id);
        if (redemptions.existsByRewardIdAndStatus(id, RedemptionStatus.PENDING)) {
            throw new ConflictException("Υπάρχουν αιτήματα σε αναμονή για το «" + r.getName()
                    + "». Διεκπεραίωσέ τα πρώτα ή κάν' το ανενεργό.");
        }
        rewards.delete(r);
        return overview();
    }

    /** Ο admin παρέδωσε το δώρο: οι πόντοι αφαιρούνται από το πορτοφόλι του χρήστη. */
    @Transactional
    public AdminRewards complete(String redemptionId, String note, String memberCode) {
        Redemption r = lockedRedemption(redemptionId);
        MemberCodeService.verify(lockedUser(r.getUserId()), memberCode);
        int balance = entries.balance(r.getUserId());
        if (balance < r.getCostPoints()) {
            throw new IllegalArgumentException(r.getUserName() + " έχει πλέον " + balance + " πόντους, λιγότερους από τους "
                    + r.getCostPoints() + " που χρειάζονται. Απόρριψε το αίτημα ή κάνε διόρθωση πόντων.");
        }
        r.resolve(RedemptionStatus.COMPLETED, clean(note));
        entries.save(new PointEntry(r.getUserId(), -r.getCostPoints(), PointReason.REDEMPTION, "Εξαργύρωση: " + r.getRewardName())
                .forRedemption(r.getId()));
        log.info("Εξαργύρωση {}: παραδόθηκε «{}» σε {} (-{} πόντοι)", r.getId(), r.getRewardName(), r.getUserEmail(), r.getCostPoints());
        return overview();
    }

    /** Ο admin απορρίπτει το αίτημα: οι πόντοι αποδεσμεύονται, δεν αφαιρείται τίποτα. */
    @Transactional
    public AdminRewards reject(String redemptionId, String note) {
        lockedRedemption(redemptionId).resolve(RedemptionStatus.REJECTED, clean(note));
        return overview();
    }

    /** Χειροκίνητη προσθήκη ή αφαίρεση πόντων, με αιτιολογία που βλέπει ο χρήστης. */
    @Transactional
    public AdminRewards adjust(String userId, int points, String note) {
        if (points == 0) throw new IllegalArgumentException("Γράψε πόσους πόντους να προστεθούν ή να αφαιρεθούν");
        AppUser u = lockedUser(userId);
        if (u.isAdmin()) throw new IllegalArgumentException("Ο admin δεν μαζεύει πόντους");
        entries.save(new PointEntry(u.getId(), points, PointReason.ADJUSTMENT, note.trim()));
        return overview();
    }

    // ---------- Βοηθητικά ----------

    /** Οι αποθηκευμένες ρυθμίσεις, ή οι προεπιλεγμένες αν ο admin δεν τις έχει αλλάξει ποτέ. */
    private RewardSettings settings() {
        return settings.findById(RewardSettings.SINGLETON_ID).orElseGet(RewardSettings::defaults);
    }

    private static Map<String, Integer> sums(List<Object[]> rows) {
        Map<String, Integer> m = new HashMap<>();
        for (Object[] row : rows) m.put((String) row[0], ((Number) row[1]).intValue());
        return m;
    }

    private Reward reward(String id) {
        return rewards.findById(id).orElseThrow(() -> new NotFoundException("Το δώρο " + id + " δεν βρέθηκε"));
    }

    private Redemption lockedRedemption(String id) {
        return redemptions.lockById(id).orElseThrow(() -> new NotFoundException("Το αίτημα " + id + " δεν βρέθηκε"));
    }

    private AppUser lockedUser(String id) {
        return users.lockById(id).orElseThrow(() -> new NotFoundException("Ο χρήστης " + id + " δεν βρέθηκε"));
    }

    private AppUser user(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow(() -> new NotFoundException("Ο χρήστης δεν βρέθηκε"));
    }

    private static String clean(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
