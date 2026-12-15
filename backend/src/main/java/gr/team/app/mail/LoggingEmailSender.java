package gr.team.app.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Για ανάπτυξη, όταν δεν έχει ρυθμιστεί SMTP: το email (μαζί με τους συνδέσμους του) γράφεται στο log
 * αντί να σταλεί. Δεν πρέπει να χρησιμοποιείται στην παραγωγή.
 */
public class LoggingEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    @Override
    public void send(EmailMessage message) {
        log.info("""
                [EMAIL δεν στάλθηκε: δεν έχει ρυθμιστεί MAIL_HOST]
                Προς: {}
                Θέμα: {}
                {}""", message.to(), message.subject(), message.text());
    }
}
