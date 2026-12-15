package gr.team.app.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.LinkedHashMap;
import java.util.Map;

/** Όλα τα σφάλματα βγαίνουν ως JSON (RFC 7807 ProblemDetail) με ελληνικό μήνυμα. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail notFound(NotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public ProblemDetail conflict(ConflictException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail integrity(DataIntegrityViolationException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Η αλλαγή συγκρούεται με υπάρχοντα δεδομένα");
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ProblemDetail badCredentials(BadCredentialsException e) {
        // Μόνο τα δικά μας (ελληνικά) μηνύματα φτάνουν στον χρήστη, ποτέ εσωτερικά του Spring Security
        String detail = e.getMessage() != null && e.getMessage().startsWith("Λάθος")
                ? e.getMessage() : "Λάθος email ή κωδικός";
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, detail);
    }

    /** 429 με Retry-After και retryAfterSeconds, ώστε το frontend να δείξει αντίστροφη μέτρηση. */
    @ExceptionHandler(TooManyAttemptsException.class)
    public ResponseEntity<ProblemDetail> tooManyAttempts(TooManyAttemptsException e) {
        long seconds = e.getRetryAfterSeconds();
        long minutes = (seconds + 59) / 60;
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                "Πάρα πολλές αποτυχημένες προσπάθειες. Δοκίμασε ξανά σε "
                        + (minutes == 1 ? "1 λεπτό." : minutes + " λεπτά."));
        pd.setProperty("retryAfterSeconds", seconds);
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(seconds))
                .body(pd);
    }

    /** 400 με code, ώστε το frontend να δείξει «ζήτησε νέο σύνδεσμο» χωρίς να ψάχνει μέσα στο μήνυμα. */
    @ExceptionHandler(InvalidResetLinkException.class)
    public ProblemDetail invalidResetLink(InvalidResetLinkException e) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        pd.setProperty("code", "INVALID_RESET_LINK");
        return pd;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail badRequest(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail tooLarge(MaxUploadSizeExceededException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE, "Το αρχείο είναι πολύ μεγάλο (έως 2 MB)");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail validation(MethodArgumentNotValidException e) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fe : e.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fe.getField(), fe.getDefaultMessage());
        }
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Μη έγκυρα στοιχεία");
        pd.setProperty("errors", errors);
        return pd;
    }
}
