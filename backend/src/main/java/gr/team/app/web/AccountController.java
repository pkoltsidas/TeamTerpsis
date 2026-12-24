package gr.team.app.web;

import gr.team.app.dto.AuthDtos.AuthResponse;
import gr.team.app.dto.AuthDtos.ChangePasswordRequest;
import gr.team.app.dto.AuthDtos.DeleteAccountRequest;
import gr.team.app.dto.AuthDtos.UpdateProfileRequest;
import gr.team.app.dto.AuthDtos.UserResponse;
import gr.team.app.exception.NotFoundException;
import gr.team.app.model.UserAvatar;
import gr.team.app.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;

/** Ρυθμίσεις λογαριασμού: ο κάθε χρήστης αλλάζει μόνο τα δικά του. */
@RestController
@RequestMapping("/api")
public class AccountController {

    private final AccountService account;

    public AccountController(AccountService account) {
        this.account = account;
    }

    /** Όνομα και email. Επιστρέφει νέο token (αν άλλαξε το email, το παλιό δεν ισχύει πια). */
    @PutMapping("/me")
    public AuthResponse updateProfile(Authentication auth, @Valid @RequestBody UpdateProfileRequest req) {
        return account.updateProfile(auth.getName(), req);
    }

    /** Ο κωδικός μέλους μου (φαίνεται κρυμμένος στο προφίλ μέχρι να πατήσω «Εμφάνιση»). */
    @GetMapping("/me/member-code")
    public java.util.Map<String, String> memberCode(Authentication auth) {
        return java.util.Map.of("memberCode", account.memberCode(auth.getName()));
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(Authentication auth, @Valid @RequestBody ChangePasswordRequest req) {
        account.changePassword(auth.getName(), req);
    }

    /** multipart/form-data με πεδίο "file". */
    @PutMapping(path = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UserResponse uploadAvatar(Authentication auth, @RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) throw new IllegalArgumentException("Δεν επιλέχθηκε φωτογραφία");
        if (file.getSize() > UserAvatar.MAX_BYTES) throw new IllegalArgumentException("Η φωτογραφία ξεπερνά τα 2 MB");
        return account.setAvatar(auth.getName(), file.getContentType(), file.getBytes());
    }

    @DeleteMapping("/me/avatar")
    public UserResponse removeAvatar(Authentication auth) {
        return account.removeAvatar(auth.getName());
    }

    /** Διαγραφή λογαριασμού: POST γιατί έχει body (τον κωδικό για επιβεβαίωση). */
    @PostMapping("/me/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(Authentication auth, @Valid @RequestBody DeleteAccountRequest req) {
        account.deleteAccount(auth.getName(), req.password());
    }

    /** Η φωτογραφία ενός χρήστη (μόνο για συνδεδεμένους). Το ?v= στο URL αλλάζει με κάθε νέα φωτογραφία. */
    @GetMapping("/users/{id}/avatar")
    public ResponseEntity<byte[]> avatar(@PathVariable String id) {
        UserAvatar a = account.avatar(id).orElseThrow(() -> new NotFoundException("Δεν υπάρχει φωτογραφία"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(a.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePrivate())
                .body(a.getData());
    }
}
