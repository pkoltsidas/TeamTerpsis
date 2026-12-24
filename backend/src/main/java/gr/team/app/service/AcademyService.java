package gr.team.app.service;

import gr.team.app.config.CacheConfig;
import gr.team.app.config.EvictAcademyCaches;
import gr.team.app.dto.AcademyDtos;
import gr.team.app.dto.AcademyDtos.*;
import gr.team.app.exception.ConflictException;
import gr.team.app.exception.NotFoundException;
import gr.team.app.enums.*;
import gr.team.app.model.*;
import gr.team.app.repository.AcademyCoachRepository;
import gr.team.app.repository.AcademyGroupRepository;
import gr.team.app.repository.AcademyMatchRepository;
import gr.team.app.repository.AcademySettingsRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static gr.team.app.dto.AcademyDtos.SESSION_ORDER;

/**
 * Η ακαδημία: τμήματα με ώρες προπονήσεων, προπονητές, αγώνες και τα κείμενα της σελίδας.
 * Οι εγγραφές/συνδρομές της ακαδημίας γίνονται σε άλλο σύστημα (εδώ μόνο ο σύνδεσμος).
 */
@Service
@Transactional(readOnly = true)
public class AcademyService {

    private static final Comparator<AcademyCoach> COACH_ORDER = Comparator
            .comparingInt(AcademyCoach::getSortOrder)
            .thenComparing(AcademyCoach::getLastName)
            .thenComparing(AcademyCoach::getFirstName);

    private final AcademyGroupRepository groups;
    private final AcademyCoachRepository coaches;
    private final AcademyMatchRepository matches;
    private final AcademySettingsRepository settings;

    public AcademyService(AcademyGroupRepository groups, AcademyCoachRepository coaches,
                          AcademyMatchRepository matches, AcademySettingsRepository settings) {
        this.groups = groups;
        this.coaches = coaches;
        this.matches = matches;
        this.settings = settings;
    }

    // ---------- Δημόσια σελίδα ----------

    /** Όλη η σελίδα σε ένα αίτημα: μόνο ενεργά τμήματα και προπονητές, κατά σειρά. */
    @Cacheable(CacheConfig.ACADEMY)
    public AcademyResponse page() {
        SettingsResponse s = settings();
        List<AcademyGroup> activeGroups = groups.findAllByOrderBySortOrderAscNameAsc().stream()
                .filter(AcademyGroup::isActive).toList();
        List<AcademyCoach> activeCoaches = coaches.findAll().stream()
                .filter(AcademyCoach::isActive).sorted(COACH_ORDER).toList();

        List<GroupView> groupViews = activeGroups.stream().map(g -> new GroupView(
                g.getId(), g.getName(), AcademyDtos.birthYears(g), g.getDescription(),
                g.getSessions().stream().sorted(SESSION_ORDER).map(SessionView::from).toList(),
                activeCoaches.stream().filter(c -> c.getGroups().contains(g)).map(GroupCoachView::from).toList()
        )).toList();

        List<CoachView> coachViews = activeCoaches.stream().map(c -> new CoachView(
                c.getId(), c.getFullName(), c.getRole(), c.getPhotoUrl(),
                // Μόνο τα ενεργά τμήματα, με τη σειρά της σελίδας
                activeGroups.stream().filter(g -> c.getGroups().contains(g)).map(AcademyGroup::getName).toList()
        )).toList();

        return new AcademyResponse(s.intro(), s.registrationUrl(), s.contactPhone(), s.contactEmail(),
                groupViews, coachViews,
                matches.findTop6ByStatusInAndGroupActiveTrueOrderByKickoffAsc(
                        List.of(MatchStatus.SCHEDULED, MatchStatus.POSTPONED)).stream().map(AcademyMatchView::from).toList(),
                matches.findTop6ByStatusAndGroupActiveTrueOrderByKickoffDesc(MatchStatus.FINISHED).stream()
                        .map(AcademyMatchView::from).toList());
    }

    /** Όλοι οι αγώνες (ή ενός τμήματος), νεότεροι πρώτα· μόνο ενεργών τμημάτων. */
    @Cacheable(cacheNames = CacheConfig.ACADEMY_MATCHES, key = "#groupId == null ? 'all' : #groupId")
    public List<AcademyMatchView> publicMatches(String groupId) {
        List<AcademyMatch> list = groupId == null
                ? matches.findByGroupActiveTrueOrderByKickoffDesc()
                : matches.findByGroupIdAndGroupActiveTrueOrderByKickoffDesc(groupId);
        return list.stream().map(AcademyMatchView::from).toList();
    }

    // ---------- Τμήματα (admin) ----------

    public List<GroupAdmin> allGroups() {
        return groups.findAllByOrderBySortOrderAscNameAsc().stream().map(GroupAdmin::from).toList();
    }

    @Transactional
    @EvictAcademyCaches
    public GroupAdmin createGroup(GroupRequest req) {
        String name = req.name().trim();
        if (groups.existsByNameIgnoreCase(name)) throw new ConflictException("Υπάρχει ήδη τμήμα «" + name + "»");
        AcademyGroup g = new AcademyGroup(name);
        // Χωρίς σειρά → στο τέλος
        int next = groups.findAll().stream().mapToInt(AcademyGroup::getSortOrder).max().orElse(-1) + 1;
        g.setSortOrder(req.sortOrder() != null ? req.sortOrder() : next);
        apply(g, req);
        return GroupAdmin.from(groups.save(g));
    }

    @Transactional
    @EvictAcademyCaches
    public GroupAdmin updateGroup(String id, GroupRequest req) {
        AcademyGroup g = findGroup(id);
        String name = req.name().trim();
        if (groups.existsByNameIgnoreCaseAndIdNot(name, id)) throw new ConflictException("Υπάρχει ήδη τμήμα «" + name + "»");
        g.setName(name);
        if (req.sortOrder() != null) g.setSortOrder(req.sortOrder());
        apply(g, req);
        return GroupAdmin.from(g);
    }

    private static void apply(AcademyGroup g, GroupRequest req) {
        if (req.birthYearFrom() != null && req.birthYearTo() != null && req.birthYearFrom() > req.birthYearTo()) {
            throw new IllegalArgumentException("Το «από» έτος γέννησης πρέπει να είναι πριν από το «έως»");
        }
        g.setBirthYearFrom(req.birthYearFrom());
        g.setBirthYearTo(req.birthYearTo());
        g.setDescription(blankToNull(req.description()));
        if (req.active() != null) g.setActive(req.active());
        List<SessionRequest> sessions = req.sessions() == null ? List.of() : req.sessions();
        g.replaceSessions(sessions.stream()
                .map(s -> new AcademySession(s.day(), s.start(), s.end(), blankToNull(s.venue())))
                .toList());
    }

    /** Η νέα σειρά: τα τμήματα παίρνουν σειρά 0, 1, 2… όπως στη λίστα· όσα λείπουν πάνε στο τέλος. */
    @Transactional
    @EvictAcademyCaches
    public List<GroupAdmin> reorderGroups(GroupOrderRequest req) {
        List<AcademyGroup> all = groups.findAllByOrderBySortOrderAscNameAsc();
        Map<String, AcademyGroup> byId = new LinkedHashMap<>();
        all.forEach(g -> byId.put(g.getId(), g));
        int order = 0;
        for (String id : req.ids()) {
            AcademyGroup g = byId.remove(id);
            if (g == null) throw new NotFoundException("Το τμήμα " + id + " δεν βρέθηκε");
            g.setSortOrder(order++);
        }
        for (AcademyGroup rest : byId.values()) rest.setSortOrder(order++);
        return allGroups();
    }

    @Transactional
    @EvictAcademyCaches
    public void deleteGroup(String id) {
        AcademyGroup g = findGroup(id);
        if (matches.existsByGroup(g)) {
            throw new ConflictException("Το τμήμα έχει αγώνες: σβήσε τους πρώτα ή κάνε το ανενεργό");
        }
        // Οι προπονητές μένουν· απλώς δεν αναλαμβάνουν πια αυτό το τμήμα
        coaches.findByGroupsContaining(g).forEach(c -> c.getGroups().remove(g));
        groups.delete(g);
    }

    private AcademyGroup findGroup(String id) {
        return groups.findById(id).orElseThrow(() -> new NotFoundException("Το τμήμα " + id + " δεν βρέθηκε"));
    }

    // ---------- Προπονητές (admin) ----------

    public List<CoachAdmin> allCoaches() {
        return coaches.findAll().stream().sorted(COACH_ORDER).map(CoachAdmin::from).toList();
    }

    @Transactional
    @EvictAcademyCaches
    public CoachAdmin createCoach(CoachRequest req) {
        AcademyCoach c = new AcademyCoach(req.firstName().trim(), req.lastName().trim());
        apply(c, req);
        return CoachAdmin.from(coaches.save(c));
    }

    @Transactional
    @EvictAcademyCaches
    public CoachAdmin updateCoach(String id, CoachRequest req) {
        AcademyCoach c = findCoach(id);
        c.setFirstName(req.firstName().trim());
        c.setLastName(req.lastName().trim());
        apply(c, req);
        return CoachAdmin.from(c);
    }

    private void apply(AcademyCoach c, CoachRequest req) {
        c.setRole(blankToNull(req.role()));
        c.setPhotoUrl(blankToNull(req.photoUrl()));
        if (req.sortOrder() != null) c.setSortOrder(req.sortOrder());
        if (req.active() != null) c.setActive(req.active());
        c.getGroups().clear();
        if (req.groupIds() != null) {
            for (String gid : new LinkedHashSet<>(req.groupIds())) c.getGroups().add(findGroup(gid));
        }
    }

    @Transactional
    @EvictAcademyCaches
    public void deleteCoach(String id) {
        coaches.delete(findCoach(id));
    }

    private AcademyCoach findCoach(String id) {
        return coaches.findById(id).orElseThrow(() -> new NotFoundException("Ο προπονητής " + id + " δεν βρέθηκε"));
    }

    // ---------- Αγώνες (admin) ----------

    /** Όλοι, και των ανενεργών τμημάτων, νεότεροι πρώτα. */
    public List<AcademyMatchView> allMatches() {
        return matches.findAllByOrderByKickoffDesc().stream().map(AcademyMatchView::from).toList();
    }

    @Transactional
    @EvictAcademyCaches
    public AcademyMatchView createMatch(MatchRequest req) {
        AcademyMatch m = new AcademyMatch(findGroup(req.groupId()), req.opponent().trim(), req.kickoff());
        apply(m, req);
        return AcademyMatchView.from(matches.save(m));
    }

    @Transactional
    @EvictAcademyCaches
    public AcademyMatchView updateMatch(String id, MatchRequest req) {
        AcademyMatch m = findMatch(id);
        m.setGroup(findGroup(req.groupId()));
        m.setOpponent(req.opponent().trim());
        m.setKickoff(req.kickoff());
        apply(m, req);
        return AcademyMatchView.from(m);
    }

    private static void apply(AcademyMatch m, MatchRequest req) {
        m.setHome(req.home());
        m.setVenue(blankToNull(req.venue()));
        m.setCompetition(blankToNull(req.competition()));
        m.setResult(req.status(), req.ourGoals(), req.theirGoals());
    }

    @Transactional
    @EvictAcademyCaches
    public void deleteMatch(String id) {
        matches.delete(findMatch(id));
    }

    private AcademyMatch findMatch(String id) {
        return matches.findById(id).orElseThrow(() -> new NotFoundException("Ο αγώνας " + id + " δεν βρέθηκε"));
    }

    // ---------- Ρυθμίσεις ----------

    /** Μέχρι να τα συμπληρώσει ο admin: όλα κενά (η σελίδα δείχνει μόνο τα τμήματα). */
    public SettingsResponse settings() {
        return settings.findById(AcademySettings.SINGLETON_ID).map(SettingsResponse::from).orElseGet(SettingsResponse::empty);
    }

    @Transactional
    @EvictAcademyCaches
    public SettingsResponse updateSettings(SettingsRequest req) {
        AcademySettings s = settings.findById(AcademySettings.SINGLETON_ID).orElseGet(AcademySettings::new);
        s.update(blankToNull(req.intro()), blankToNull(req.registrationUrl()),
                blankToNull(req.contactPhone()), blankToNull(req.contactEmail()));
        return SettingsResponse.from(settings.save(s));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
