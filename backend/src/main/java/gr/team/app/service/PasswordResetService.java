package gr.team.app.service;

import gr.team.app.exception.InvalidResetLinkException;
import gr.team.app.mail.AccountEvents.PasswordChanged;
import gr.team.app.mail.AccountEvents.PasswordResetRequested;
import gr.team.app.model.AppUser;
import gr.team.app.model.PasswordResetToken;
import gr.team.app.repository.AppUserRepository;
import gr.team.app.repository.PasswordResetTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * «Ξέχασα τον κωδικό» (OWASP Forgot Password Cheat Sheet):
 * <ul>
 *   <li>Ίδια απάντηση είτε υπάρχει το email είτε όχι (δεν φαίνεται ποια email έχουν λογαριασμό).</li>
 *   <li>Token 256 bit από SecureRandom· στη βάση μόνο το SHA-256 του.</li>
 *   <li>Λήξη σε {@code validFor}, μίας χρήσης, και κάθε νέο αίτημα ακυρώνει τα προηγούμενα.</li>
 *   <li>Το πολύ ένα email ανά {@code cooldown} για τον ίδιο χρήστη (όχι spam στο inbox του).</li>
 *   <li>Μετά την αλλαγή: αποσύνδεση από όλες τις συσκευές και ειδοποίηση με email.</li>
 * </ul>
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppUserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final ApplicationEventPublisher events;
    private final String frontendUrl;
    private final Duration validFor;
    private final Duration cooldown;

    public PasswordResetService(AppUserRepository users, PasswordResetTokenRepository tokens,
                                PasswordEncoder encoder, ApplicationEventPublisher events,
                                @Value("${app.frontend-url}") String frontendUrl,
                                @Value("${app.password-reset.valid-minutes:30}") long validMinutes,
                                @Value("${app.password-reset.cooldown-seconds:60}") long cooldownSeconds) {
        this.users = users;
        this.tokens = tokens;
        this.encoder = encoder;
        this.events = events;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
        this.validFor = Duration.ofMinutes(validMinutes);
        this.cooldown = Duration.ofSeconds(cooldownSeconds);
    }

    /** Δεν πετάει ποτέ για άγνωστο email: ο καλών παίρνει πάντα την ίδια απάντηση. */
    @Transactional
    public void requestReset(String rawEmail) {
        String email = rawEmail.trim().toLowerCase();
        AppUser user = users.findByEmailIgnoreCase(email).orElse(null);
        if (user == null) {
            log.info("Αίτημα επαναφοράς κωδικού για άγνωστο email");
            return;
        }
        Instant now = Instant.now();
        if (tokens.existsByUserIdAndCreatedAtAfter(user.getId(), now.minus(cooldown))) {
            log.info("Αίτημα επαναφοράς κωδικού για {} αγνοήθηκε (στάλθηκε πριν από λιγότερο από {}s)",
                    user.getId(), cooldown.toSeconds());
            return;
        }
        tokens.deleteAllForUser(user.getId());

        String token = newToken();
        tokens.save(new PasswordResetToken(user.getId(), hash(token), now.plus(validFor)));
        String link = UriComponentsBuilder.fromUriString(frontendUrl).path("/reset-password")
                .queryParam("token", token).build().toUriString();
        events.publishEvent(new PasswordResetRequested(user.getEmail(), user.getFullName(), link, validFor));
        log.info("Στάλθηκε σύνδεσμος επαναφοράς κωδικού στον χρήστη {}", user.getId());
    }

    /** Για να δείξει το frontend από την αρχή αν ο σύνδεσμος ισχύει, πριν γράψει ο χρήστης κωδικό. */
    @Transactional(readOnly = true)
    public void verify(String token) {
        validToken(token);
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        PasswordResetToken t = validToken(token);
        AppUser user = users.findById(t.getUserId()).orElseThrow(() -> new InvalidResetLinkException());
        if (encoder.matches(newPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Ο νέος κωδικός είναι ίδιος με τον τρέχοντα");
        }
        user.setPasswordHash(encoder.encode(newPassword));
        user.setPasswordChangedAt(Instant.now()); // ακυρώνει όλα τα tokens σύνδεσης που υπήρχαν
        // Ο σύνδεσμος ήρθε στο email του, άρα το email επιβεβαιώθηκε
        user.setEmailVerified(true);
        tokens.deleteAllForUser(user.getId());
        events.publishEvent(new PasswordChanged(user.getEmail(), user.getFullName(), true));
        log.info("Ο χρήστης {} άλλαξε κωδικό μέσω συνδέσμου επαναφοράς", user.getId());
    }

    @Scheduled(fixedDelayString = "PT1H")
    @Transactional
    public void purgeExpired() {
        int n = tokens.deleteExpired(Instant.now());
        if (n > 0) log.debug("Σβήστηκαν {} ληγμένοι σύνδεσμοι επαναφοράς", n);
    }

    // ---------------------------------------------------------------------------------------------

    private PasswordResetToken validToken(String token) {
        if (token == null || token.isBlank() || token.length() > 100) throw new InvalidResetLinkException();
        return tokens.findByTokenHash(hash(token))
                .filter(t -> !t.isExpired(Instant.now()))
                .orElseThrow(() -> new InvalidResetLinkException());
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
