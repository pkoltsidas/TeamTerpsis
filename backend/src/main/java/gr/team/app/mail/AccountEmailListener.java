package gr.team.app.mail;

import gr.team.app.mail.AccountEvents.PasswordChanged;
import gr.team.app.mail.AccountEvents.PasswordResetRequested;
import gr.team.app.mail.AccountEvents.UserRegistered;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Στέλνει τα email <b>μετά το commit</b> και <b>ασύγχρονα</b>: ένα αργό ή πεσμένο SMTP δεν καθυστερεί
 * ούτε αποτυγχάνει την εγγραφή, και δεν φεύγει email για κάτι που τελικά δεν αποθηκεύτηκε.
 */
@Component
public class AccountEmailListener {

    private static final Logger log = LoggerFactory.getLogger(AccountEmailListener.class);

    private final EmailSender sender;
    private final AccountEmails emails;

    public AccountEmailListener(EmailSender sender, AccountEmails emails) {
        this.sender = sender;
        this.emails = emails;
    }

    @Async
    @TransactionalEventListener
    public void onRegistered(UserRegistered e) {
        send(emails.welcome(e.email(), e.fullName()));
    }

    @Async
    @TransactionalEventListener
    public void onResetRequested(PasswordResetRequested e) {
        send(emails.passwordReset(e.email(), e.fullName(), e.link(), e.validFor()));
    }

    @Async
    @TransactionalEventListener
    public void onPasswordChanged(PasswordChanged e) {
        send(emails.passwordChanged(e.email(), e.fullName(), e.signedOutEverywhere()));
    }

    private void send(EmailMessage m) {
        try {
            sender.send(m);
        } catch (RuntimeException ex) {
            // Δεν γράφουμε το περιεχόμενο (μπορεί να έχει σύνδεσμο επαναφοράς)
            log.error("Αποτυχία αποστολής email «{}» στο {}", m.subject(), m.to(), ex);
        }
    }
}
