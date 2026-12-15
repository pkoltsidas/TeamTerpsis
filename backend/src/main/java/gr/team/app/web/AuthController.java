package gr.team.app.web;

import gr.team.app.dto.AuthDtos.AuthResponse;
import gr.team.app.dto.AuthDtos.ForgotPasswordRequest;
import gr.team.app.dto.AuthDtos.ResetPasswordRequest;
import gr.team.app.dto.AuthDtos.VerifyResetTokenRequest;
import gr.team.app.dto.AuthDtos.LoginRequest;
import gr.team.app.dto.AuthDtos.RegisterRequest;
import gr.team.app.dto.AuthDtos.UserResponse;
import gr.team.app.service.AuthService;
import gr.team.app.service.PasswordResetService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService auth;
    private final PasswordResetService passwordReset;

    public AuthController(AuthService auth, PasswordResetService passwordReset) {
        this.auth = auth;
        this.passwordReset = passwordReset;
    }

    /** Εγγραφή: όνομα, email, κωδικός → επιστρέφει token, ο χρήστης είναι αμέσως μέσα. */
    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    /**
     * Η IP μετράει για το όριο προσπαθειών. Πίσω από reverse proxy ρύθμισε το
     * {@code server.forward-headers-strategy}, αλλιώς όλοι φαίνονται με την IP του proxy.
     */
    @PostMapping("/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest request) {
        return auth.login(req, request.getRemoteAddr());
    }

    // ---------- Ξέχασα τον κωδικό ----------

    /** Πάντα 202, είτε υπάρχει λογαριασμός με αυτό το email είτε όχι. */
    @PostMapping("/auth/password/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
        passwordReset.requestReset(req.email());
    }

    /** 204 αν ο σύνδεσμος ισχύει, 400 αν όχι. POST ώστε το token να μη γράφεται στα access logs. */
    @PostMapping("/auth/password/reset/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verifyResetToken(@Valid @RequestBody VerifyResetTokenRequest req) {
        passwordReset.verify(req.token());
    }

    @PostMapping("/auth/password/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        passwordReset.resetPassword(req.token(), req.newPassword());
    }

    /** Ποιος είμαι (το frontend το χρησιμοποιεί για να δείξει ή όχι το κουμπί admin). */
    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return UserResponse.from(auth.currentUser(authentication.getName()));
    }
}
