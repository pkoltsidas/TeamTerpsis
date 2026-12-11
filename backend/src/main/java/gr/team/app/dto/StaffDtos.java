package gr.team.app.dto;

import gr.team.app.model.StaffMember;
import gr.team.app.model.StaffRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Τεχνικό επιτελείο. */
public final class StaffDtos {

    private StaffDtos() { }

    public record StaffRequest(
            @NotBlank @Size(max = 60) String firstName,
            @NotBlank @Size(max = 60) String lastName,
            @NotNull StaffRole role,
            @Size(max = 1000) @Pattern(regexp = "^$|^https://.+", message = "πρέπει να ξεκινά με https://") String photoUrl,
            Boolean active
    ) { }

    public record StaffResponse(
            String id, String firstName, String lastName, String fullName,
            StaffRole role, String roleLabel, String photoUrl, boolean active
    ) {
        public static StaffResponse from(StaffMember s) {
            return new StaffResponse(s.getId(), s.getFirstName(), s.getLastName(), s.getFullName(),
                    s.getRole(), s.getRole().getLabel(), s.getPhotoUrl(), s.isActive());
        }
    }
}
