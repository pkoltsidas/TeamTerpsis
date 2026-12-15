package gr.team.app.service;

import gr.team.app.dto.AuthDtos.AuthResponse;
import gr.team.app.dto.AuthDtos.LoginRequest;
import gr.team.app.dto.AuthDtos.RegisterRequest;
import gr.team.app.dto.AuthDtos.UserResponse;
import gr.team.app.exception.ConflictException;
import gr.team.app.exception.NotFoundException;
import gr.team.app.exception.TooManyAttemptsException;
import gr.team.app.mail.AccountEvents.UserRegistered;
import gr.team.app.model.AppUser;
import gr.team.app.repository.AppUserRepository;
import gr.team.app.security.JwtService;
import gr.team.app.security.LoginAttemptService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final LoginAttemptService attempts;
    private final ApplicationEventPublisher events;
    /** Για σύγκριση όταν το email δεν υπάρχει (ίδιος χρόνος απόκρισης, βλ. login). */
    private final String dummyHash;

    public AuthService(AppUserRepository users, PasswordEncoder encoder, JwtService jwt,
                       LoginAttemptService attempts, ApplicationEventPublisher events) {
        this.users = users;
        this.events = events;
        this.encoder = encoder;
        this.jwt = jwt;
        this.attempts = attempts;
        this.dummyHash = encoder.encode(UUID.randomUUID().toString());
    }

    /** Ανοιχτή εγγραφή, χωρίς έγκριση: ο χρήστης μπαίνει αμέσως. */
    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Υπάρχει ήδη λογαριασμός με αυτό το email");
        }
        AppUser user = users.save(new AppUser(req.fullName().trim(), email, encoder.encode(req.password())));
        events.publishEvent(new UserRegistered(user.getEmail(), user.getFullName()));
        return new AuthResponse(jwt.createToken(user), UserResponse.from(user));
    }

    /**
     * Όριο προσπαθειών: βλ. {@link LoginAttemptService}. Όσο είναι κλειδωμένο δεν ελέγχεται καν ο κωδικός.
     * Το ίδιο μήνυμα και (περίπου) ο ίδιος χρόνος απόκρισης είτε υπάρχει το email είτε όχι,
     * ώστε να μη φαίνεται ποια email έχουν λογαριασμό.
     */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req, String clientIp) {
        String email = normalize(req.email());
        LoginAttemptService.Permit permit = attempts.tryAcquire(email, clientIp);
        if (!permit.allowed()) throw new TooManyAttemptsException(permit.retryAfterSeconds());

        AppUser user = users.findByEmailIgnoreCase(email).orElse(null);
        // Χωρίς χρήστη συγκρίνουμε με ψεύτικο hash: το bcrypt κοστίζει τον ίδιο χρόνο και στις δύο περιπτώσεις
        boolean ok = encoder.matches(req.password(), user != null ? user.getPasswordHash() : dummyHash)
                && user != null;
        if (!ok) {
            int remaining = attempts.onFailure(email, clientIp);
            if (remaining == 0) throw new TooManyAttemptsException(attempts.secondsLocked(email, clientIp));
            throw new BadCredentialsException(remaining == 1
                    ? "Λάθος email ή κωδικός. Απομένει 1 προσπάθεια."
                    : "Λάθος email ή κωδικός. Απομένουν " + remaining + " προσπάθειες.");
        }
        attempts.onSuccess(email, clientIp);
        return new AuthResponse(jwt.createToken(user), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public AppUser currentUser(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new NotFoundException("Ο χρήστης δεν βρέθηκε"));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase();
    }
}
