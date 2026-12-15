package gr.team.app.exception;

/** Πάρα πολλές αποτυχημένες συνδέσεις: ο λογαριασμός είναι προσωρινά κλειδωμένος. */
public class TooManyAttemptsException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyAttemptsException(long retryAfterSeconds) {
        super("Πάρα πολλές αποτυχημένες προσπάθειες σύνδεσης");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() { return retryAfterSeconds; }
}
