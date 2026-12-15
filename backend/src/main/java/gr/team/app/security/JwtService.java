package gr.team.app.security;

import gr.team.app.model.AppUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

/** Φτιάχνει και ελέγχει τα JWT tokens που παίρνει ο χρήστης όταν συνδέεται. */
@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private final SecretKey key;
    private final Duration ttl;

    public JwtService(@Value("${app.jwt.secret:}") String secret,
                      @Value("${app.jwt.expiration-days:30}") long expirationDays) {
        if (secret == null || secret.isBlank()) {
            log.warn("Δεν ορίστηκε JWT_SECRET: χρησιμοποιείται τυχαίο κλειδί και οι χρήστες θα αποσυνδέονται σε κάθε restart.");
            this.key = Jwts.SIG.HS256.key().build();
        } else {
            byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < 32) {
                throw new IllegalStateException("Το JWT_SECRET πρέπει να έχει τουλάχιστον 32 χαρακτήρες");
            }
            this.key = Keys.hmacShaKeyFor(bytes);
        }
        this.ttl = Duration.ofDays(expirationDays);
    }

    public String createToken(AppUser user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getEmail())
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }

    /** Email και χρόνος έκδοσης ενός έγκυρου token. */
    public record TokenInfo(String email, Instant issuedAt) { }

    /** Τα στοιχεία του token, αν η υπογραφή είναι σωστή και δεν έχει λήξει. */
    public Optional<TokenInfo> parse(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (claims.getSubject() == null || claims.getIssuedAt() == null) return Optional.empty();
            return Optional.of(new TokenInfo(claims.getSubject(), claims.getIssuedAt().toInstant()));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Το email του token, αν η υπογραφή είναι σωστή και δεν έχει λήξει. */
    public Optional<String> emailFromToken(String token) {
        return parse(token).map(TokenInfo::email);
    }
}
