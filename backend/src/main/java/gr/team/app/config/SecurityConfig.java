package gr.team.app.config;

import gr.team.app.repository.AppUserRepository;
import gr.team.app.security.JwtAuthFilter;
import gr.team.app.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class SecurityConfig {

    /**
     * Κανόνες πρόσβασης:
     *  - /api/auth/**   : ανοιχτά (εγγραφή, σύνδεση)
     *  - /actuator/health : ανοιχτό (health check)
     *  - /api/payments/viva/webhook : ανοιχτό (η Viva δεν έχει token· το αποτέλεσμα ελέγχεται με τη Viva)
     *  - /api/payments/fake/** : ανοιχτό, αλλά υπάρχει μόνο με VIVA_ENV=fake (τοπικές δοκιμές)
     *  - /api/admin/**  : μόνο ADMIN
     *  - όλα τα άλλα    : οποιοσδήποτε συνδεδεμένος χρήστης
     */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService,
                                            AppUserRepository users) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)          // stateless API με Bearer token
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/auth/**", "/error").permitAll()
                        // Health check του Docker (ο Caddy δεν το προωθεί, άρα δεν φαίνεται στο internet)
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        // Webhook πληρωμών της Viva: δεν εμπιστευόμαστε το περιεχόμενο, ρωτάμε τη Viva
                        .requestMatchers("/api/payments/viva/webhook").permitAll()
                        // Ψεύτικη σελίδα πληρωμής (μόνο με VIVA_ENV=fake, αλλιώς 404)
                        .requestMatchers("/api/payments/fake/**").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterBefore(new JwtAuthFilter(jwtService, users), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Δηλώνεται ώστε το Spring Boot να μη φτιάξει δικό του προσωρινό χρήστη με τυχαίο κωδικό. */
    @Bean
    UserDetailsService userDetailsService(AppUserRepository users) {
        return email -> users.findByEmailIgnoreCase(email)
                .map(u -> User.withUsername(u.getEmail())
                        .password(u.getPasswordHash())
                        .roles(u.getRole().name())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException(email));
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins}") List<String> origins) {
        CorsConfiguration cfg = new CorsConfiguration();
        cfg.setAllowedOrigins(origins);
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cfg.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cfg);
        return source;
    }
}
