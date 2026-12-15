package gr.team.app.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.time.Duration;

/** Τα κείμενα των email του λογαριασμού. Ό,τι έρχεται από τον χρήστη (π.χ. όνομα) γίνεται escape στο HTML. */
@Component
public class AccountEmails {

    private final String teamName;
    private final String frontendUrl;

    public AccountEmails(@Value("${app.mail.team-name}") String teamName,
                         @Value("${app.frontend-url}") String frontendUrl) {
        this.teamName = teamName;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    public EmailMessage welcome(String to, String fullName) {
        String subject = "Καλώς ήρθες στην " + teamName + "!";
        String text = """
                Γεια σου %s,

                Ο λογαριασμός σου δημιουργήθηκε. Από εδώ και πέρα βλέπεις ανακοινώσεις, αγώνες,
                αποτελέσματα και βαθμολογία της ομάδας σε ένα μέρος.

                Μπες στην εφαρμογή: %s

                Αν δεν έκανες εσύ εγγραφή, αγνόησε αυτό το μήνυμα.

                %s
                """.formatted(fullName, frontendUrl, teamName);
        String body = """
                <p>Γεια σου <strong>%s</strong>,</p>
                <p>Ο λογαριασμός σου δημιουργήθηκε. Από εδώ και πέρα βλέπεις ανακοινώσεις, αγώνες,
                αποτελέσματα και βαθμολογία της ομάδας σε ένα μέρος.</p>
                %s
                <p style="color:#4a5670;font-size:13px">Αν δεν έκανες εσύ εγγραφή, αγνόησε αυτό το μήνυμα.</p>
                """.formatted(esc(fullName), button(frontendUrl, "Μπες στην εφαρμογή"));
        return new EmailMessage(to, subject, text, layout(subject, body));
    }

    public EmailMessage passwordReset(String to, String fullName, String link, Duration validFor) {
        String subject = "Αλλαγή κωδικού";
        long minutes = validFor.toMinutes();
        String text = """
                Γεια σου %s,

                Λάβαμε αίτημα για αλλαγή του κωδικού σου. Άνοιξε τον παρακάτω σύνδεσμο για να ορίσεις νέο κωδικό:

                %s

                Ο σύνδεσμος ισχύει για %d λεπτά και μόνο για μία χρήση.
                Αν δεν το ζήτησες εσύ, αγνόησε αυτό το μήνυμα: ο κωδικός σου δεν αλλάζει.

                %s
                """.formatted(fullName, link, minutes, teamName);
        String body = """
                <p>Γεια σου <strong>%s</strong>,</p>
                <p>Λάβαμε αίτημα για αλλαγή του κωδικού σου. Πάτησε το κουμπί για να ορίσεις νέο κωδικό.</p>
                %s
                <p style="color:#4a5670;font-size:13px">Ο σύνδεσμος ισχύει για %d λεπτά και μόνο για μία χρήση.<br>
                Αν δεν το ζήτησες εσύ, αγνόησε αυτό το μήνυμα: ο κωδικός σου δεν αλλάζει.</p>
                <p style="color:#4a5670;font-size:12px;word-break:break-all">Αν δεν λειτουργεί το κουμπί, αντίγραψε αυτόν τον σύνδεσμο:<br>%s</p>
                """.formatted(esc(fullName), button(link, "Ορισμός νέου κωδικού"), minutes, esc(link));
        return new EmailMessage(to, subject, text, layout(subject, body));
    }

    public EmailMessage passwordChanged(String to, String fullName, boolean signedOutEverywhere) {
        String subject = "Ο κωδικός σου άλλαξε";
        String resetUrl = frontendUrl + "/forgot-password";
        String what = signedOutEverywhere
                ? "Ο κωδικός του λογαριασμού σου μόλις άλλαξε και αποσυνδέθηκες από όλες τις συσκευές."
                : "Ο κωδικός του λογαριασμού σου μόλις άλλαξε.";
        String text = """
                Γεια σου %s,

                %s

                Αν δεν το έκανες εσύ, άλλαξε αμέσως τον κωδικό σου: %s

                %s
                """.formatted(fullName, what, resetUrl, teamName);
        String body = """
                <p>Γεια σου <strong>%s</strong>,</p>
                <p>%s</p>
                <p>Αν <strong>δεν</strong> το έκανες εσύ, άλλαξε αμέσως τον κωδικό σου.</p>
                %s
                """.formatted(esc(fullName), esc(what), button(resetUrl, "Αλλαγή κωδικού"));
        return new EmailMessage(to, subject, text, layout(subject, body));
    }

    // ---------------------------------------------------------------------------------------------

    private String layout(String title, String body) {
        return """
                <!doctype html>
                <html lang="el"><head><meta charset="utf-8"><title>%s</title></head>
                <body style="margin:0;padding:24px;background:#f2f5fa;font-family:Arial,Helvetica,sans-serif;color:#14213d">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"><tr><td align="center">
                    <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"
                           style="max-width:520px;background:#ffffff;border-radius:16px;overflow:hidden">
                      <tr><td style="background:#0B3C8C;color:#ffffff;padding:20px 24px;font-size:18px;font-weight:bold">%s</td></tr>
                      <tr><td style="padding:24px;font-size:15px;line-height:1.5">%s</td></tr>
                    </table>
                  </td></tr></table>
                </body></html>
                """.formatted(esc(title), esc(teamName), body);
    }

    private static String button(String url, String label) {
        return """
                <p style="margin:24px 0"><a href="%s" style="background:#0B3C8C;color:#ffffff;text-decoration:none;
                padding:12px 20px;border-radius:10px;font-weight:bold;display:inline-block">%s</a></p>
                """.formatted(esc(url), esc(label));
    }

    private static String esc(String s) {
        return HtmlUtils.htmlEscape(s == null ? "" : s, "UTF-8");
    }
}
