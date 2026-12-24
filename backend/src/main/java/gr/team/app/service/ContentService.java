package gr.team.app.service;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import gr.team.app.config.EvictLeagueCaches;
import gr.team.app.config.CacheConfig;
import gr.team.app.dto.AnnouncementDtos.AnnouncementRequest;
import gr.team.app.dto.AnnouncementDtos.AnnouncementResponse;
import gr.team.app.dto.PlayerDtos.PlayerRequest;
import gr.team.app.dto.PlayerDtos.PlayerResponse;
import gr.team.app.exception.ConflictException;
import gr.team.app.exception.NotFoundException;
import gr.team.app.model.Announcement;
import gr.team.app.model.AppUser;
import gr.team.app.enums.NewsSection;
import gr.team.app.model.Player;
import gr.team.app.repository.AnnouncementRepository;
import gr.team.app.repository.LineupEntryRepository;
import gr.team.app.repository.MatchEventRepository;
import gr.team.app.repository.PlayerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/** Ανακοινώσεις και ρόστερ. */
@Service
@Transactional(readOnly = true)
public class ContentService {

    /** Τερματοφύλακες → αμυντικοί → μέσοι → επιθετικοί, και μέσα σε κάθε θέση κατά νούμερο. */
    private static final Comparator<Player> ROSTER_ORDER = Comparator
            .comparing(Player::getPosition)
            .thenComparing(Player::getShirtNumber, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Player::getLastName);

    private final AnnouncementRepository announcements;
    private final PlayerRepository players;
    private final LineupEntryRepository lineups;
    private final MatchEventRepository events;

    public ContentService(AnnouncementRepository announcements, PlayerRepository players,
                          LineupEntryRepository lineups, MatchEventRepository events) {
        this.announcements = announcements;
        this.players = players;
        this.lineups = lineups;
        this.events = events;
    }

    // ---------- Ανακοινώσεις ----------

    /** Οι ανακοινώσεις μίας ενότητας: ομάδα (σελίδα «Νέα») ή ακαδημία. */
    @Cacheable(cacheNames = CacheConfig.ANNOUNCEMENTS, key = "'all:' + #section")
    public List<AnnouncementResponse> allAnnouncements(NewsSection section) {
        return announcements.findBySectionOrderByPinnedDescCreatedAtDesc(section).stream().map(AnnouncementResponse::from).toList();
    }

    /** Για την αρχική: μόνο της ομάδας, όχι της ακαδημίας. */
    @Cacheable(cacheNames = CacheConfig.ANNOUNCEMENTS, key = "'latest'")
    public List<AnnouncementResponse> latestAnnouncements() {
        return announcements.findTop3BySectionOrderByPinnedDescCreatedAtDesc(NewsSection.TEAM).stream()
                .map(AnnouncementResponse::from).toList();
    }

    @Cacheable(cacheNames = CacheConfig.ANNOUNCEMENTS, key = "'id:' + #id")
    public AnnouncementResponse announcement(String id) {
        return AnnouncementResponse.from(findAnnouncement(id));
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.ANNOUNCEMENTS, allEntries = true)
    public AnnouncementResponse createAnnouncement(AnnouncementRequest req, AppUser author) {
        Announcement a = new Announcement(req.title().trim(), req.body(), author);
        a.setImageUrl(req.imageUrl());
        a.setPinned(req.pinned());
        a.setSection(sectionOf(req));
        return AnnouncementResponse.from(announcements.save(a));
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.ANNOUNCEMENTS, allEntries = true)
    public AnnouncementResponse updateAnnouncement(String id, AnnouncementRequest req) {
        Announcement a = findAnnouncement(id);
        a.setTitle(req.title().trim());
        a.setBody(req.body());
        a.setImageUrl(req.imageUrl());
        a.setPinned(req.pinned());
        a.setSection(sectionOf(req));
        return AnnouncementResponse.from(a);
    }

    /** Χωρίς ενότητα (παλιοί clients) → της ομάδας. */
    private static NewsSection sectionOf(AnnouncementRequest req) {
        return req.section() == null ? NewsSection.TEAM : req.section();
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.ANNOUNCEMENTS, allEntries = true)
    public void deleteAnnouncement(String id) {
        announcements.delete(findAnnouncement(id));
    }

    private Announcement findAnnouncement(String id) {
        return announcements.findById(id)
                .orElseThrow(() -> new NotFoundException("Η ανακοίνωση " + id + " δεν βρέθηκε"));
    }

    // ---------- Ρόστερ ----------

    /** Για τους χρήστες: μόνο οι ενεργοί παίκτες. */
    @Cacheable(CacheConfig.ROSTER)
    public List<PlayerResponse> activeRoster() {
        return players.findByActiveTrue().stream().sorted(ROSTER_ORDER).map(PlayerResponse::from).toList();
    }

    /** Για τον admin: και όσοι έφυγαν. */
    public List<PlayerResponse> fullRoster() {
        return players.findAll().stream().sorted(ROSTER_ORDER).map(PlayerResponse::from).toList();
    }

    @Transactional
    @EvictLeagueCaches
    @CacheEvict(cacheNames = CacheConfig.ROSTER, allEntries = true)
    public PlayerResponse createPlayer(PlayerRequest req) {
        Player p = new Player(req.firstName().trim(), req.lastName().trim(), req.shirtNumber(), req.position());
        applyDetails(p, req);
        return PlayerResponse.from(players.save(p));
    }

    @Transactional
    @EvictLeagueCaches
    @CacheEvict(cacheNames = CacheConfig.ROSTER, allEntries = true)
    public PlayerResponse updatePlayer(String id, PlayerRequest req) {
        Player p = findPlayer(id);
        p.setFirstName(req.firstName().trim());
        p.setLastName(req.lastName().trim());
        p.setShirtNumber(req.shirtNumber());
        p.setPosition(req.position());
        applyDetails(p, req);
        return PlayerResponse.from(p);
    }

    private static void applyDetails(Player p, PlayerRequest req) {
        p.setPhotoUrl(req.photoUrl());
        if (req.active() != null) p.setActive(req.active());
        p.setBirthDate(req.birthDate());
        p.setBio(req.bio() == null || req.bio().isBlank() ? null : req.bio().trim());
    }

    @Transactional
    @EvictLeagueCaches
    @CacheEvict(cacheNames = CacheConfig.ROSTER, allEntries = true)
    public void deletePlayer(String id) {
        Player p = findPlayer(id);
        if (lineups.existsByPlayer(p) || events.existsByPlayerOrOtherPlayer(p, p)) {
            throw new ConflictException("Ο παίκτης υπάρχει σε συνθέσεις ή γεγονότα αγώνων· κάν' τον ανενεργό αντί να τον σβήσεις");
        }
        players.delete(p);
    }

    private Player findPlayer(String id) {
        return players.findById(id).orElseThrow(() -> new NotFoundException("Ο παίκτης " + id + " δεν βρέθηκε"));
    }
}
