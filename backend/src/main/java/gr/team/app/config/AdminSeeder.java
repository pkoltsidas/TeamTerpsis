package gr.team.app.config;

import gr.team.app.model.AppUser;
import gr.team.app.enums.Role;
import gr.team.app.repository.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Στην εκκίνηση, φτιάχνει τον admin από τα ADMIN_EMAIL / ADMIN_PASSWORD.
 * Αν ο λογαριασμός υπάρχει ήδη, του δίνει ρόλο ADMIN. Ο κωδικός ΔΕΝ αλλάζει σε επόμενες εκκινήσεις.
 */
@Component
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;
    private final String name;

    public AdminSeeder(AppUserRepository users, PasswordEncoder encoder,
                       @Value("${app.admin.email:}") String email,
                       @Value("${app.admin.password:}") String password,
                       @Value("${app.admin.name:Admin}") String name) {
        this.users = users;
        this.encoder = encoder;
        this.email = email == null ? "" : email.trim().toLowerCase();
        this.password = password;
        this.name = name;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password == null || password.isBlank()) {
            if (!users.existsByRole(Role.ADMIN)) {
                log.warn("Δεν υπάρχει admin. Όρισε ADMIN_EMAIL και ADMIN_PASSWORD και ξεκίνα ξανά την εφαρμογή.");
            }
            return;
        }
        users.findByEmailIgnoreCase(email).ifPresentOrElse(u -> {
            if (u.getRole() != Role.ADMIN) {
                u.setRole(Role.ADMIN);
                log.info("Ο χρήστης {} έγινε admin.", email);
            }
        }, () -> {
            if (password.length() < 8) {
                throw new IllegalStateException("Το ADMIN_PASSWORD πρέπει να έχει τουλάχιστον 8 χαρακτήρες");
            }
            AppUser admin = new AppUser(name, email, encoder.encode(password));
            admin.setRole(Role.ADMIN);
            admin.setEmailVerified(true);
            users.save(admin);
            log.info("Δημιουργήθηκε ο admin {}.", email);
        });
    }
}
