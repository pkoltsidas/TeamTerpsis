package gr.team.app.dto;

import gr.team.app.dto.LeagueDtos.Outcome;
import gr.team.app.model.AcademyCoach;
import gr.team.app.model.AcademyGroup;
import gr.team.app.model.AcademyMatch;
import gr.team.app.model.AcademySession;
import gr.team.app.model.AcademySettings;
import gr.team.app.enums.MatchStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

/** Ακαδημία: τμήματα, προπονήσεις, προπονητές, αγώνες. Κανένα στοιχείο των παιδιών. */
public final class AcademyDtos {

    private AcademyDtos() { }

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] DAY_LABELS =
            {"Δευτέρα", "Τρίτη", "Τετάρτη", "Πέμπτη", "Παρασκευή", "Σάββατο", "Κυριακή"};

    /** Δευτέρα → Κυριακή, και μέσα στη μέρα κατά ώρα. */
    public static final Comparator<AcademySession> SESSION_ORDER = Comparator
            .comparing(AcademySession::getDayOfWeek)
            .thenComparing(AcademySession::getStartTime);

    public static String dayLabel(DayOfWeek d) {
        return DAY_LABELS[d.getValue() - 1];
    }

    /** «2013–2014», «2013» ή null. */
    public static String birthYears(AcademyGroup g) {
        Integer from = g.getBirthYearFrom(), to = g.getBirthYearTo();
        if (from == null && to == null) return null;
        if (from == null || to == null || from.equals(to)) return String.valueOf(from != null ? from : to);
        return from + "–" + to;
    }

    // ---------- Δημόσια σελίδα ----------

    /** Μία προπόνηση: day = MONDAY…, dayLabel = «Δευτέρα», ώρες «17:30». */
    public record SessionView(DayOfWeek day, String dayLabel, String start, String end, String venue) {
        public static SessionView from(AcademySession s) {
            return new SessionView(s.getDayOfWeek(), AcademyDtos.dayLabel(s.getDayOfWeek()),
                    s.getStartTime().format(HH_MM), s.getEndTime().format(HH_MM), s.getVenue());
        }
    }

    public record GroupCoachView(String fullName, String role, String photoUrl) {
        public static GroupCoachView from(AcademyCoach c) {
            return new GroupCoachView(c.getFullName(), c.getRole(), c.getPhotoUrl());
        }
    }

    public record GroupView(String id, String name, String birthYears, String description,
                            List<SessionView> sessions, List<GroupCoachView> coaches) { }

    public record CoachView(String id, String fullName, String role, String photoUrl, List<String> groupNames) { }

    public record AcademyMatchView(
            String id, String groupId, String groupName, String opponent, Instant kickoff, boolean home,
            String venue, String competition, MatchStatus status, Integer ourGoals, Integer theirGoals,
            /** Από τη δική μας σκοπιά· null αν δεν έχει τελειώσει. */
            Outcome outcome
    ) {
        public static AcademyMatchView from(AcademyMatch m) {
            Outcome outcome = null;
            if (m.getStatus() == MatchStatus.FINISHED && m.getOurGoals() != null && m.getTheirGoals() != null) {
                int ours = m.getOurGoals(), theirs = m.getTheirGoals();
                outcome = ours > theirs ? Outcome.WIN : ours == theirs ? Outcome.DRAW : Outcome.LOSS;
            }
            return new AcademyMatchView(m.getId(), m.getGroup().getId(), m.getGroup().getName(), m.getOpponent(),
                    m.getKickoff(), m.isHome(), m.getVenue(), m.getCompetition(), m.getStatus(),
                    m.getOurGoals(), m.getTheirGoals(), outcome);
        }
    }

    public record AcademyResponse(
            String intro, String registrationUrl, String contactPhone, String contactEmail,
            List<GroupView> groups, List<CoachView> coaches,
            List<AcademyMatchView> upcoming, List<AcademyMatchView> results
    ) { }

    // ---------- Admin ----------

    public record SessionRequest(
            @NotNull DayOfWeek day,
            @NotNull LocalTime start,
            @NotNull LocalTime end,
            @Size(max = 120) String venue
    ) { }

    public record GroupRequest(
            @NotBlank @Size(max = 40) String name,
            @Min(1990) @Max(2100) Integer birthYearFrom,
            @Min(1990) @Max(2100) Integer birthYearTo,
            @Size(max = 500) String description,
            Integer sortOrder,
            Boolean active,
            /** Αντικαθιστά όλες τις ώρες του τμήματος· null = καμία. */
            @Size(max = 20) List<@Valid @NotNull SessionRequest> sessions
    ) { }

    public record GroupAdmin(
            String id, String name, Integer birthYearFrom, Integer birthYearTo, String birthYears,
            String description, int sortOrder, boolean active, List<SessionView> sessions
    ) {
        public static GroupAdmin from(AcademyGroup g) {
            return new GroupAdmin(g.getId(), g.getName(), g.getBirthYearFrom(), g.getBirthYearTo(), AcademyDtos.birthYears(g),
                    g.getDescription(), g.getSortOrder(), g.isActive(),
                    g.getSessions().stream().sorted(SESSION_ORDER).map(SessionView::from).toList());
        }
    }

    /** Η νέα σειρά των τμημάτων: όλα τα ids, με τη σειρά που θα εμφανίζονται. */
    public record GroupOrderRequest(@NotNull @Size(max = 100) List<@NotBlank String> ids) { }

    public record CoachRequest(
            @NotBlank @Size(max = 60) String firstName,
            @NotBlank @Size(max = 60) String lastName,
            @Size(max = 80) String role,
            @Size(max = 1000) @Pattern(regexp = "^$|^https://.+", message = "πρέπει να ξεκινά με https://") String photoUrl,
            @Size(max = 50) List<@NotBlank String> groupIds,
            Integer sortOrder,
            Boolean active
    ) { }

    public record CoachAdmin(
            String id, String firstName, String lastName, String fullName, String role, String photoUrl,
            List<String> groupIds, List<String> groupNames, int sortOrder, boolean active
    ) {
        public static CoachAdmin from(AcademyCoach c) {
            List<AcademyGroup> groups = c.getGroups().stream()
                    .sorted(Comparator.comparingInt(AcademyGroup::getSortOrder).thenComparing(AcademyGroup::getName))
                    .toList();
            return new CoachAdmin(c.getId(), c.getFirstName(), c.getLastName(), c.getFullName(), c.getRole(),
                    c.getPhotoUrl(), groups.stream().map(AcademyGroup::getId).toList(),
                    groups.stream().map(AcademyGroup::getName).toList(), c.getSortOrder(), c.isActive());
        }
    }

    public record MatchRequest(
            @NotBlank String groupId,
            @NotBlank @Size(max = 100) String opponent,
            @NotNull Instant kickoff,
            boolean home,
            @Size(max = 120) String venue,
            @Size(max = 80) String competition,
            @NotNull MatchStatus status,
            @Min(0) @Max(99) Integer ourGoals,
            @Min(0) @Max(99) Integer theirGoals
    ) { }

    public record SettingsRequest(
            @Size(max = 2000) String intro,
            @Size(max = 500) @Pattern(regexp = "^$|^https://.+", message = "πρέπει να ξεκινά με https://") String registrationUrl,
            @Size(max = 40) String contactPhone,
            @Email @Size(max = 120) String contactEmail
    ) { }

    public record SettingsResponse(String intro, String registrationUrl, String contactPhone, String contactEmail) {
        public static SettingsResponse from(AcademySettings s) {
            return new SettingsResponse(s.getIntro(), s.getRegistrationUrl(), s.getContactPhone(), s.getContactEmail());
        }

        public static SettingsResponse empty() {
            return new SettingsResponse(null, null, null, null);
        }
    }
}
