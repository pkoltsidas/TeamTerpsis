package gr.team.app.web;

import gr.team.app.dto.AuthDtos.AuthResponse;
import gr.team.app.dto.AuthDtos.LoginRequest;
import gr.team.app.dto.AuthDtos.RegisterRequest;
import gr.team.app.dto.AuthDtos.UserResponse;
import gr.team.app.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    /** Εγγραφή: όνομα, email, κωδικός → επιστρέφει token, ο χρήστης είναι αμέσως μέσα. */
    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }

    /** Ποιος είμαι (το frontend το χρησιμοποιεί για να δείξει ή όχι το κουμπί admin). */
    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return UserResponse.from(auth.currentUser(authentication.getName()));
    }
}
