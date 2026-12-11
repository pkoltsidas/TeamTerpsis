package gr.team.app.service;

import gr.team.app.dto.AuthDtos.AuthResponse;
import gr.team.app.dto.AuthDtos.LoginRequest;
import gr.team.app.dto.AuthDtos.RegisterRequest;
import gr.team.app.dto.AuthDtos.UserResponse;
import gr.team.app.exception.ConflictException;
import gr.team.app.exception.NotFoundException;
import gr.team.app.model.AppUser;
import gr.team.app.repository.AppUserRepository;
import gr.team.app.security.JwtService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(AppUserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    /** Ανοιχτή εγγραφή, χωρίς έγκριση: ο χρήστης μπαίνει αμέσως. */
    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Υπάρχει ήδη λογαριασμός με αυτό το email");
        }
        AppUser user = users.save(new AppUser(req.fullName().trim(), email, encoder.encode(req.password())));
        return new AuthResponse(jwt.createToken(user), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        AppUser user = users.findByEmailIgnoreCase(normalize(req.email()))
                .filter(u -> encoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("bad credentials"));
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
