package gr.team.app.dto;

import gr.team.app.model.AppUser;
import gr.team.app.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class AuthDtos {

    private AuthDtos() { }

    public record RegisterRequest(
            @NotBlank @Size(max = 100) String fullName,
            @NotBlank @Email @Size(max = 200) String email,
            @NotBlank @Size(min = 8, max = 100) String password
    ) { }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) { }

    // ---------- Ξέχασα τον κωδικό ----------

    public record ForgotPasswordRequest(@NotBlank @Email @Size(max = 200) String email) { }

    public record VerifyResetTokenRequest(@NotBlank @Size(max = 100) String token) { }

    public record ResetPasswordRequest(
            @NotBlank @Size(max = 100) String token,
            @NotBlank @Size(min = 8, max = 100) String newPassword
    ) { }

    public record AuthResponse(String token, UserResponse user) { }

    /** avatarUrl: null αν δεν έχει φωτογραφία. Θέλει κι αυτό το Authorization header. */
    public record UserResponse(String id, String fullName, String email, Role role, Instant createdAt, String avatarUrl) {
        public static UserResponse from(AppUser u) {
            String avatar = u.getAvatarVersion() == null ? null
                    : "/api/users/" + u.getId() + "/avatar?v=" + u.getAvatarVersion();
            return new UserResponse(u.getId(), u.getFullName(), u.getEmail(), u.getRole(), u.getCreatedAt(), avatar);
        }
    }

    // ---------- Ο λογαριασμός μου ----------

    /** Για αλλαγή email χρειάζεται και ο τρέχων κωδικός. */
    public record UpdateProfileRequest(
            @NotBlank @Size(max = 100) String fullName,
            @NotBlank @Email @Size(max = 200) String email,
            String currentPassword
    ) { }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 100) String newPassword
    ) { }

    public record DeleteAccountRequest(@NotBlank String password) { }
}
