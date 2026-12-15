package gr.team.app.mail;

/** Στέλνει email. Υλοποιήσεις: {@link SmtpEmailSender} (παραγωγή) και {@link LoggingEmailSender} (ανάπτυξη). */
public interface EmailSender {

    void send(EmailMessage message);
}
