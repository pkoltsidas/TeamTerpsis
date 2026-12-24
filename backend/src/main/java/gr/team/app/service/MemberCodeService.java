package gr.team.app.service;

import gr.team.app.model.AppUser;
import gr.team.app.repository.AppUserRepository;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

/**
 * Κωδικός μέλους: 10ψήφιος αριθμός, μοναδικός ανά χρήστη. Δίνεται στην εγγραφή και ζητείται από τον admin
 * στις πληρωμές με μετρητά και στην παράδοση δώρων, ώστε να μη γίνει καταχώριση σε λάθος λογαριασμό.
 */
@Service
public class MemberCodeService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppUserRepository users;

    public MemberCodeService(AppUserRepository users) {
        this.users = users;
    }

    /** Τυχαίος 10ψήφιος αριθμός (χωρίς μηδενικό μπροστά). */
    public static String randomCode() {
        return String.valueOf(1_000_000_000L + RANDOM.nextLong(9_000_000_000L));
    }

    /** Κωδικός που δεν τον έχει κανείς άλλος. */
    public String unusedCode() {
        String code;
        do {
            code = randomCode();
        } while (users.existsByMemberCode(code));
        return code;
    }

    /** Ο admin έγραψε τον κωδικό που του έδωσε το μέλος: πρέπει να είναι ακριβώς αυτός του λογαριασμού. */
    public static void verify(AppUser u, String typed) {
        String code = typed == null ? "" : typed.replaceAll("[\\s-]", "");
        if (code.isEmpty()) {
            throw new IllegalArgumentException("Γράψε τον κωδικό μέλους του/της " + u.getFullName());
        }
        if (u.getMemberCode() == null || !u.getMemberCode().equals(code)) {
            throw new IllegalArgumentException("Ο κωδικός μέλους δεν ταιριάζει με τον λογαριασμό του/της " + u.getFullName()
                    + ". Έλεγξε ότι είναι το σωστό μέλος.");
        }
    }
}
