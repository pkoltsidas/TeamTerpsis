package gr.team.app.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** Η σελίδα «Σύλλογος»: ίδιο σχήμα με το ABOUT του frontend (core/about-content.ts). */
public final class AboutDtos {

    private AboutDtos() { }

    public record AboutFact(@NotBlank @Size(max = 40) String label, @NotBlank @Size(max = 100) String value) { }

    public record HistoryEvent(
            @NotBlank @Size(max = 20) String year,
            @NotBlank @Size(max = 150) String title,
            @Size(max = 1000) String text
    ) { }

    public record TeamValue(@NotBlank @Size(max = 60) String title, @Size(max = 500) String text) { }

    /**
     * Στοιχεία επικοινωνίας. Όλα προαιρετικά: ό,τι μείνει κενό δεν εμφανίζεται.
     * Οι σύνδεσμοι πρέπει να είναι https://, ώστε να μη χωράει κάτι σαν javascript: σε link.
     */
    public record TeamContact(
            @Size(max = 30) @Pattern(regexp = "^$|^[+0-9 ()\\-]{5,30}$", message = "μη έγκυρο τηλέφωνο") String phone,
            @Size(max = 200) @Email String email,
            @Size(max = 150) String street,
            @Size(max = 10) String postalCode,
            @Size(max = 100) String city,
            @Size(max = 300) @Pattern(regexp = "^$|^https://.+", message = "πρέπει να ξεκινά με https://") String facebookUrl,
            @Size(max = 300) @Pattern(regexp = "^$|^https://.+", message = "πρέπει να ξεκινά με https://") String instagramUrl
    ) {
        public static TeamContact empty() {
            return new TeamContact("", "", "", "", "", "", "");
        }

        /** Χωρίς κενά στην αρχή/τέλος και χωρίς null. */
        public TeamContact cleaned() {
            return new TeamContact(t(phone), t(email), t(street), t(postalCode), t(city), t(facebookUrl), t(instagramUrl));
        }

        private static String t(String s) { return s == null ? "" : s.trim(); }
    }

    /** Ο admin στέλνει ολόκληρη τη σελίδα: αντικαθιστά την προηγούμενη. */
    public record AboutRequest(
            @NotNull @Size(max = 8) List<@Valid @NotNull AboutFact> facts,
            @NotNull @Size(max = 10) List<@NotBlank @Size(max = 2000) String> intro,
            @NotNull @Size(max = 50) List<@Valid @NotNull HistoryEvent> history,
            @NotNull @Size(max = 12) List<@Valid @NotNull TeamValue> values,
            /** Προαιρετικό: αν λείπει, η επικοινωνία μένει κενή. */
            @Valid TeamContact contact
    ) { }

    /** updatedAt: null αν δεν την έχει αλλάξει ακόμα ο admin (δείχνει τα αρχικά κείμενα). */
    public record AboutResponse(
            List<AboutFact> facts,
            List<String> intro,
            List<HistoryEvent> history,
            List<TeamValue> values,
            TeamContact contact,
            Instant updatedAt
    ) { }
}
