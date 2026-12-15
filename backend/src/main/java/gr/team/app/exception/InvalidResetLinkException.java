package gr.team.app.exception;

/** Ο σύνδεσμος επαναφοράς κωδικού δεν υπάρχει, έληξε ή χρησιμοποιήθηκε ήδη. */
public class InvalidResetLinkException extends RuntimeException {
    public InvalidResetLinkException() {
        super("Ο σύνδεσμος δεν είναι έγκυρος ή έχει λήξει. Ζήτησε νέο.");
    }
}
