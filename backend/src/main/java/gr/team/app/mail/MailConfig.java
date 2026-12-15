package gr.team.app.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

/** Με MAIL_HOST τα email στέλνονται μέσω SMTP· χωρίς αυτό γράφονται μόνο στο log (ανάπτυξη). */
@Configuration
public class MailConfig {

    private static final Logger log = LoggerFactory.getLogger(MailConfig.class);

    @Bean
    EmailSender emailSender(ObjectProvider<JavaMailSender> mailSender,
                            @Value("${spring.mail.host:}") String host,
                            @Value("${app.mail.from}") String from) {
        JavaMailSender smtp = mailSender.getIfAvailable();
        if (host.isBlank() || smtp == null) {
            log.warn("Δεν ορίστηκε MAIL_HOST: τα email ΔΕΝ στέλνονται, γράφονται μόνο στο log. ΟΚ για δοκιμές, όχι για παραγωγή.");
            return new LoggingEmailSender();
        }
        return new SmtpEmailSender(smtp, from);
    }
}
