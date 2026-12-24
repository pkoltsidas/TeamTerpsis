package gr.team.app.service;

import gr.team.app.dto.AuthDtos.AuthResponse;
import gr.team.app.dto.AuthDtos.ChangePasswordRequest;
import gr.team.app.dto.AuthDtos.UpdateProfileRequest;
import gr.team.app.dto.AuthDtos.UserResponse;
import gr.team.app.exception.ConflictException;
import gr.team.app.exception.NotFoundException;
import gr.team.app.model.AppUser;
import gr.team.app.model.UserAvatar;
import gr.team.app.repository.AppUserRepository;
import gr.team.app.repository.UserAvatarRepository;
import gr.team.app.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Ο χρήστης διαχειρίζεται τον δικό του λογαριασμό: όνομα, email, κωδικός, φωτογραφία, διαγραφή.
 * Λάθος τρέχων κωδικός → 400 (όχι 401: το frontend αποσυνδέει σε κάθε 401).
 */
@Service
@Transactional(readOnly = true)
public class AccountService {

    private final AppUserRepository users;
    private final UserAvatarRepository avatars;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final RewardService rewards;
    private final MemberCodeService memberCodes;

    public AccountService(AppUserRepository users, UserAvatarRepository avatars,
                          PasswordEncoder encoder, JwtService jwt, RewardService rewards,
                          MemberCodeService memberCodes) {
        this.users = users;
        this.memberCodes = memberCodes;
        this.avatars = avatars;
        this.encoder = encoder;
        this.jwt = jwt;
        this.rewards = rewards;
    }

    /** Επιστρέφει νέο token: το token κρατάει το email, οπότε το παλιό παύει να ισχύει αν αλλάξει. */
    @Transactional
    public AuthResponse updateProfile(String currentEmail, UpdateProfileRequest req) {
        AppUser u = user(currentEmail);
        String newEmail = req.email().trim().toLowerCase();

        if (!newEmail.equalsIgnoreCase(u.getEmail())) {
            checkPassword(u, req.currentPassword());
            if (users.existsByEmailIgnoreCase(newEmail)) {
                throw new ConflictException("Υπάρχει ήδη λογαριασμός με αυτό το email");
            }
            u.setEmail(newEmail);
            u.setEmailVerified(false);
        }
        u.setFullName(req.fullName().trim());
        users.flush();
        return new AuthResponse(jwt.createToken(u), UserResponse.from(u));
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest req) {
        AppUser u = user(email);
        checkPassword(u, req.currentPassword());
        if (encoder.matches(req.newPassword(), u.getPasswordHash())) {
            throw new IllegalArgumentException("Ο νέος κωδικός είναι ίδιος με τον τρέχοντα");
        }
        u.setPasswordHash(encoder.encode(req.newPassword()));
    }

    @Transactional
    public UserResponse setAvatar(String email, String contentType, byte[] data) {
        AppUser u = user(email);
        String type = detectImageType(data);
        if (type == null || (contentType != null && !contentType.startsWith("image/"))) {
            throw new IllegalArgumentException("Η φωτογραφία πρέπει να είναι JPG, PNG ή WebP");
        }
        avatars.findById(u.getId()).ifPresentOrElse(
                a -> a.replace(type, data),
                () -> avatars.save(new UserAvatar(u.getId(), type, data)));
        u.setAvatarVersion(System.currentTimeMillis());
        return UserResponse.from(u);
    }

    @Transactional
    public UserResponse removeAvatar(String email) {
        AppUser u = user(email);
        avatars.deleteById(u.getId());
        u.setAvatarVersion(null);
        return UserResponse.from(u);
    }

    public Optional<UserAvatar> avatar(String userId) {
        return avatars.findById(userId);
    }

    /** Διαγραφή του δικού μου λογαριασμού, με επιβεβαίωση κωδικού. Ο admin δεν σβήνεται από εδώ. */
    @Transactional
    public void deleteAccount(String email, String password) {
        AppUser u = user(email);
        checkPassword(u, password);
        if (u.isAdmin()) {
            throw new IllegalArgumentException("Ο λογαριασμός admin δεν μπορεί να διαγραφεί από εδώ");
        }
        avatars.findById(u.getId()).ifPresent(avatars::delete);
        rewards.forgetUser(u.getId());
        users.delete(u);
    }

    /** Ο admin αφαιρεί έναν χρήστη (μαζί με τη φωτογραφία του). Ο admin δεν αφαιρείται από εδώ. */
    @Transactional
    public void deleteByAdmin(String userId) {
        AppUser u = users.findById(userId).orElseThrow(() -> new NotFoundException("Ο χρήστης " + userId + " δεν βρέθηκε"));
        if (u.isAdmin()) {
            throw new IllegalArgumentException("Ο admin δεν μπορεί να αφαιρεθεί από εδώ");
        }
        avatars.findById(u.getId()).ifPresent(avatars::delete);
        rewards.forgetUser(u.getId());
        users.delete(u);
    }

    // ---------- Βοηθητικά ----------

    @Transactional
    public String memberCode(String email) {
        AppUser u = user(email);
        if (u.getMemberCode() == null) u.setMemberCode(memberCodes.unusedCode()); // πριν τρέξει η ανάθεση στην εκκίνηση
        return u.getMemberCode();
    }

    private AppUser user(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow(() -> new NotFoundException("Ο χρήστης δεν βρέθηκε"));
    }

    private void checkPassword(AppUser u, String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Γράψε τον τρέχοντα κωδικό σου");
        }
        if (!encoder.matches(password, u.getPasswordHash())) {
            throw new IllegalArgumentException("Ο τρέχων κωδικός δεν είναι σωστός");
        }
    }

    /** Από τα πρώτα bytes, όχι από ό,τι λέει ο browser: δεχόμαστε μόνο πραγματικές εικόνες. */
    static String detectImageType(byte[] d) {
        if (d == null || d.length < 12) return null;
        if ((d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) return "image/jpeg";
        if ((d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return "image/png";
        if (d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F' && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P')
            return "image/webp";
        return null;
    }
}
