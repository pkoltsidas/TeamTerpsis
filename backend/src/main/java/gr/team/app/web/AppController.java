package gr.team.app.web;

import gr.team.app.dto.AboutDtos.AboutResponse;
import gr.team.app.dto.AnnouncementDtos.AnnouncementResponse;
import gr.team.app.dto.HomeResponse;
import gr.team.app.dto.LeagueDtos.MatchResponse;
import gr.team.app.dto.LeagueDtos.TeamResponse;
import gr.team.app.dto.MatchDetailDtos.MatchDetails;
import gr.team.app.dto.PlayerDtos.PlayerResponse;
import gr.team.app.dto.PlayerStatsDtos.PlayerProfile;
import gr.team.app.dto.PlayerStatsDtos.PlayerStats;
import gr.team.app.dto.PlayerStatsDtos.StatsOverview;
import gr.team.app.dto.StaffDtos.StaffResponse;
import gr.team.app.dto.StandingRow;
import gr.team.app.enums.NewsSection;
import gr.team.app.service.AboutService;
import gr.team.app.service.ContentService;
import gr.team.app.service.LeagueService;
import gr.team.app.service.MatchDetailService;
import gr.team.app.service.PlayerStatsService;
import gr.team.app.service.StaffService;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Οι σελίδες ενημέρωσης του app: μία ομάδα endpoints για κάθε οθόνη. Ανοιχτές και για επισκέπτες
 * (δημόσιο site, μόνο GET), εκτός από την ηλικία των παικτών που τη βλέπουν μόνο τα μέλη.
 */
@RestController
@RequestMapping("/api")
public class AppController {

    private final LeagueService league;
    private final ContentService content;
    private final MatchDetailService matchDetails;
    private final AboutService about;
    private final StaffService staff;
    private final PlayerStatsService stats;

    public AppController(LeagueService league, ContentService content, MatchDetailService matchDetails,
                         AboutService about, StaffService staff, PlayerStatsService stats) {
        this.staff = staff;
        this.stats = stats;
        this.league = league;
        this.content = content;
        this.matchDetails = matchDetails;
        this.about = about;
    }

    /** Η σελίδα «Σύλλογος»: στοιχεία, ποιοι είμαστε, ιστορία, αξίες. */
    @GetMapping("/about")
    public AboutResponse about() {
        return about.get();
    }

    /** Αρχική: επόμενος αγώνας, τελευταίο αποτέλεσμα, θέση στη βαθμολογία, 3 τελευταίες ανακοινώσεις. */
    @GetMapping("/home")
    public HomeResponse home() {
        return new HomeResponse(
                league.ourUpcoming().stream().findFirst().orElse(null),
                league.ourResults().stream().findFirst().orElse(null),
                // από τη (cached) βαθμολογία, όχι νέος υπολογισμός
                league.standings().stream().filter(StandingRow::ourTeam).findFirst().orElse(null),
                content.latestAnnouncements());
    }

    /** ?section=ACADEMY για της ακαδημίας· χωρίς section → της ομάδας (σελίδα «Νέα»). */
    @GetMapping("/announcements")
    public List<AnnouncementResponse> announcements(@RequestParam(defaultValue = "TEAM") NewsSection section) {
        return content.allAnnouncements(section);
    }

    @GetMapping("/announcements/{id}")
    public AnnouncementResponse announcement(@PathVariable String id) {
        return content.announcement(id);
    }

    /**
     * Αγώνες: view=upcoming (προεπιλογή) | results | league-upcoming | league-results | all.
     * upcoming / results: μόνο οι δικοί μας. league-*: όλες οι ομάδες του ομίλου. all: όλοι, χρονολογικά.
     */
    @GetMapping("/matches")
    public List<MatchResponse> matches(@RequestParam(defaultValue = "upcoming") String view) {
        return switch (view) {
            case "upcoming" -> league.ourUpcoming();
            case "results" -> league.ourResults();
            case "league-upcoming" -> league.leagueUpcoming();
            case "league-results" -> league.leagueResults();
            case "all" -> league.allMatches();
            default -> throw new IllegalArgumentException(
                    "Το view πρέπει να είναι upcoming, results, league-upcoming, league-results ή all");
        };
    }

    /** Ένας αγώνας με γκολ, κάρτες, αλλαγές και σύνθεση. */
    @GetMapping("/matches/{id}")
    public MatchDetails match(@PathVariable String id) {
        return matchDetails.details(id);
    }

    @GetMapping("/standings")
    public List<StandingRow> standings() {
        return league.standings();
    }

    @GetMapping("/players")
    public List<PlayerResponse> roster(Authentication auth) {
        List<PlayerResponse> roster = content.activeRoster();
        return isMember(auth) ? roster : roster.stream().map(PlayerResponse::withoutAge).toList();
    }

    /** Στατιστικά σεζόν: συμμετοχές, λεπτά, γκολ, ασίστ, κάρτες (από τους ολοκληρωμένους αγώνες μας). */
    @GetMapping("/players/stats")
    public List<PlayerStats> playerStats() {
        return stats.seasonStats();
    }

    /** Σύνοψη στατιστικών: γκολ ομάδας ανά ημίχρονο, κάθε πόσα λεπτά γκολ, πρώτοι σε λεπτά/γκολ/κάρτες. */
    @GetMapping("/players/stats/overview")
    public StatsOverview statsOverview() {
        return stats.overview();
    }

    /** Ένας παίκτης: στοιχεία, σύνολα και αγώνας-αγώνας. */
    @GetMapping("/players/{id}")
    public PlayerProfile player(@PathVariable String id, Authentication auth) {
        PlayerProfile profile = stats.profile(id);
        return isMember(auth) ? profile
                : new PlayerProfile(profile.player().withoutAge(), profile.totals(), profile.matches());
    }

    /** Τεχνικό επιτελείο (ενεργοί): προπονητής, γυμναστής, ιατρός. */
    @GetMapping("/staff")
    public List<StaffResponse> staff() {
        return staff.active();
    }

    @GetMapping("/teams")
    public List<TeamResponse> teams() {
        return league.allTeams();
    }

    /**
     * Η ηλικία των παικτών είναι μόνο για μέλη. Κρύβεται εδώ, ΜΕΤΑ το cache των services: το cached αποτέλεσμα
     * είναι ίδιο για όλους, και το ETag βγαίνει από την τελική απάντηση (άλλο για επισκέπτη, άλλο για μέλος).
     */
    private static boolean isMember(Authentication auth) {
        return auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
    }
}
