package gr.team.app.audit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Το ΜΟΝΟ σημείο που κρύβει μυστικά από τις εγγραφές του audit, πριν πάνε στη Mongo ή στο αρχείο.
 * <ul>
 *   <li>Headers Authorization / Proxy-Authorization → «Bearer ***» / «Basic ***»· Cookie / Set-Cookie → «***».</li>
 *   <li>Body (JSON ή φόρμα), σε οποιοδήποτε βάθος: access_token, client_secret, apiKey, Key, password
 *       (και τα συγγενικά τους) → «***». Τα ονόματα συγκρίνονται χωρίς κεφαλαία/μικρά.</li>
 *   <li>Κείμενο (body που δεν είναι JSON, URL, μηνύματα σφαλμάτων): «όνομα=τιμή» / «"όνομα":"τιμή"» → ***.</li>
 * </ul>
 */
public final class AuditRedactor {

    public static final String MASK = "***";

    /** Ονόματα πεδίων που δεν αποθηκεύονται ποτέ (σε πεζά). */
    private static final Set<String> SECRET_KEYS = Set.of(
            "access_token", "refresh_token", "id_token", "token", "client_secret", "clientsecret",
            "apikey", "api_key", "key", "password", "secret");

    private static final Set<String> AUTH_HEADERS = Set.of("authorization", "proxy-authorization");
    private static final Set<String> COOKIE_HEADERS = Set.of("cookie", "set-cookie");

    /** Για κείμενο: όνομα μυστικού, μετά = ή :, μετά η τιμή (με ή χωρίς εισαγωγικά). */
    private static final Pattern SECRET_IN_TEXT = Pattern.compile(
            "(?i)(\"?(?:access_token|refresh_token|id_token|client_secret|apikey|api_key|key|password|secret)\"?\\s*[=:]\\s*)(\"[^\"]*\"|[^&\\s,;}\"]+)");

    private AuditRedactor() { }

    /** Κρύβει τα μυστικά της εγγραφής (επιτόπου) και την επιστρέφει. */
    public static PaymentAuditEntry redact(PaymentAuditEntry e) {
        if (e.getRequest() != null) {
            PaymentAuditEntry.Request r = e.getRequest();
            e.request(new PaymentAuditEntry.Request(r.method(), text(r.url()), headers(r.headers()), value(r.body())));
        }
        if (e.getResponse() != null) {
            PaymentAuditEntry.Response r = e.getResponse();
            e.response(new PaymentAuditEntry.Response(r.status(), headers(r.headers()), value(r.body())));
        }
        if (e.getError() != null) {
            e.error(new PaymentAuditEntry.Error(e.getError().type(), text(e.getError().message())));
        }
        if (e.getDetails() != null) {
            @SuppressWarnings("unchecked")
            Map<String, Object> d = (Map<String, Object>) value(e.getDetails());
            e.details(d);
        }
        return e;
    }

    static Map<String, String> headers(Map<String, String> headers) {
        if (headers == null) return null;
        Map<String, String> out = new LinkedHashMap<>();
        headers.forEach((name, v) -> {
            String lower = name.toLowerCase(Locale.ROOT);
            if (AUTH_HEADERS.contains(lower)) out.put(name, authScheme(v) + MASK);
            else if (COOKIE_HEADERS.contains(lower)) out.put(name, MASK);
            else out.put(name, text(v));
        });
        return out;
    }

    /** Αναδρομικά: Map / List / κείμενο. */
    static Object value(Object v) {
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            m.forEach((k, val) -> {
                String key = String.valueOf(k);
                out.put(key, SECRET_KEYS.contains(key.toLowerCase(Locale.ROOT)) && val != null ? MASK : value(val));
            });
            return out;
        }
        if (v instanceof List<?> l) {
            List<Object> out = new ArrayList<>(l.size());
            l.forEach(x -> out.add(value(x)));
            return out;
        }
        if (v instanceof String s) return text(s);
        return v;
    }

    static String text(String s) {
        if (s == null || s.isEmpty()) return s;
        Matcher m = SECRET_IN_TEXT.matcher(s);
        return m.find() ? m.replaceAll(r -> Matcher.quoteReplacement(r.group(1) + MASK)) : s;
    }

    /** «Bearer abc» → «Bearer », «Basic xyz» → «Basic », οτιδήποτε άλλο → «». */
    private static String authScheme(String value) {
        if (value == null) return "";
        int space = value.indexOf(' ');
        return space > 0 ? value.substring(0, space + 1) : "";
    }
}
