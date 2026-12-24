package gr.team.app.dto;

import gr.team.app.enums.PointReason;
import gr.team.app.enums.RedemptionStatus;
import gr.team.app.enums.*;
import gr.team.app.model.*;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

/** Πόντοι, αγαπημένος παίκτης, κατάλογος δώρων και εξαργυρώσεις. */
public final class RewardDtos {

    private RewardDtos() { }

    /** Πόσους πόντους δίνει κάθε ενέργεια. */
    public record Rules(int pointsPerGoal, int pointsPerAssist, int pointsPerOnTimeMonth,
                        int pointsPerCleanSheet, int pointsPerPenaltySave) {
        public static Rules from(RewardSettings s) {
            return new Rules(s.getPointsPerGoal(), s.getPointsPerAssist(), s.getPointsPerOnTimeMonth(),
                    s.getPointsPerCleanSheet(), s.getPointsPerPenaltySave());
        }
    }

    public record FavoritePlayer(String playerId, String fullName, Integer shirtNumber, String photoUrl,
                                 String positionLabel, boolean active, Instant since) { }

    public record RewardItem(String id, String name, String description, int costPoints, boolean active) {
        public static RewardItem from(Reward r) {
            return new RewardItem(r.getId(), r.getName(), r.getDescription(), r.getCostPoints(), r.isActive());
        }
    }

    public record RedemptionResponse(String id, String userId, String userName, String userEmail, String rewardId,
                                     String rewardName, int costPoints, RedemptionStatus status, String adminNote,
                                     Instant requestedAt, Instant resolvedAt) {
        public static RedemptionResponse from(Redemption r) {
            return new RedemptionResponse(r.getId(), r.getUserId(), r.getUserName(), r.getUserEmail(), r.getRewardId(),
                    r.getRewardName(), r.getCostPoints(), r.getStatus(), r.getAdminNote(), r.getRequestedAt(), r.getResolvedAt());
        }
    }

    public record PointEntryResponse(String id, int points, PointReason reason, String reasonLabel, String description,
                                     String matchId, Instant createdAt) {
        public static PointEntryResponse from(PointEntry e) {
            return new PointEntryResponse(e.getId(), e.getPoints(), e.getReason(), e.getReason().getLabel(),
                    e.getDescription(), e.getMatchId(), e.getCreatedAt());
        }
    }

    /**
     * Το πορτοφόλι μου. balance: όλοι οι πόντοι μου· reserved: δεσμευμένοι σε αιτήματα που περιμένουν τον admin·
     * available = balance - reserved: όσοι μπορώ να ξοδέψω τώρα.
     */
    public record MyRewards(int balance, int reserved, int available, FavoritePlayer favorite, Rules rules,
                            List<RewardItem> catalog, List<RedemptionResponse> redemptions,
                            List<PointEntryResponse> history) { }

    /**
     * Σύνοψη για το μενού και την ειδοποίηση (μικρή, ώστε να ζητιέται συχνά): οι πόντοι μου και
     * ποια δώρα μπορώ να πάρω τώρα (κόστος ≤ available). Το frontend θυμάται ποια έχει ήδη δει ο χρήστης.
     */
    public record RewardSummary(int balance, int available, List<String> affordableRewardIds) { }

    /** playerId null = χωρίς αγαπημένο. */
    public record FavoriteRequest(@Size(max = 12) String playerId) { }

    public record RedeemRequest(@NotBlank @Size(max = 12) String rewardId) { }

    // ---------- Admin ----------

    public record MemberPoints(String userId, String fullName, String email, int balance, int reserved,
                               String favoritePlayerName) { }

    public record AdminRewards(Rules rules, List<RewardItem> catalog, List<RedemptionResponse> pending,
                               List<RedemptionResponse> recent, List<MemberPoints> members) { }

    public record RulesRequest(@Min(0) @Max(10_000) int pointsPerGoal,
                               @Min(0) @Max(10_000) int pointsPerAssist,
                               @Min(0) @Max(10_000) int pointsPerOnTimeMonth,
                               /** Null = κρατάει την τρέχουσα τιμή. */
                               @Min(0) @Max(10_000) Integer pointsPerCleanSheet,
                               @Min(0) @Max(10_000) Integer pointsPerPenaltySave) { }

    public record RewardRequest(@NotBlank @Size(max = 100) String name,
                                @Size(max = 500) String description,
                                @Min(1) @Max(1_000_000) int costPoints,
                                Boolean active) { }

    /** Πόσα αιτήματα εξαργύρωσης περιμένουν τον admin (το νούμερο στην καρτέλα «Επιβραβεύσεις»). */
    public record PendingCount(long count) { }

    public record ResolveRequest(@Size(max = 200) String note) { }

    /** Παράδοση δώρου: ο κωδικός μέλους που δίνει ο χρήστης επιβεβαιώνει ότι είναι αυτός που το ζήτησε. */
    public record CompleteRequest(@Size(max = 200) String note, @Size(max = 20) String memberCode) { }

    /** Διόρθωση από τον admin: θετικοί προσθέτουν, αρνητικοί αφαιρούν. */
    public record AdjustRequest(@Min(-1_000_000) @Max(1_000_000) int points,
                                @NotBlank @Size(max = 200) String note) { }
}
