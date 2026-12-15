package gr.team.app.security;

import gr.team.app.repository.AppUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Διαβάζει το "Authorization: Bearer <token>" σε κάθε αίτημα.
 * Φορτώνει τον χρήστη από τη βάση κάθε φορά, ώστε ένας χρήστης που αφαίρεσε ο admin
 * να χάνει αμέσως την πρόσβαση, ακόμα κι αν το token του δεν έχει λήξει.
 * (Δεν είναι @Component: το δημιουργεί το SecurityConfig, για να μη δηλωθεί δύο φορές.)
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final AppUserRepository users;

    public JwtAuthFilter(JwtService jwtService, AppUserRepository users) {
        this.jwtService = jwtService;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            jwtService.parse(header.substring(7))
                    .flatMap(t -> users.findByEmailIgnoreCase(t.email())
                            // μετά από επαναφορά κωδικού, τα παλιά tokens δεν ισχύουν
                            .filter(u -> u.acceptsTokenIssuedAt(t.issuedAt())))
                    .ifPresent(user -> {
                        var auth = new UsernamePasswordAuthenticationToken(
                                user.getEmail(), null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
                        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    });
        }
        chain.doFilter(request, response);
    }
}
