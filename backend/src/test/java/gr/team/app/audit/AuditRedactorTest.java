package gr.team.app.audit;

import gr.team.app.enums.AuditDirection;
import gr.team.app.enums.AuditKind;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Κανένα μυστικό δεν περνάει τον AuditRedactor: headers, body σε οποιοδήποτε βάθος, κείμενο. */
class AuditRedactorTest {

    @Test
    void hidesAuthorizationButKeepsScheme() {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Authorization", "Bearer eyJhbGciOi.secret.token");
        h.put("proxy-authorization", "Basic dXNlcjpwYXNz");
        h.put("Cookie", "session=abc");
        h.put("Content-Type", "application/json");
        PaymentAuditEntry e = new PaymentAuditEntry(AuditDirection.OUTBOUND, AuditKind.VIVA_TOKEN)
                .request(new PaymentAuditEntry.Request("POST", "https://x/connect/token", h, null));

        Map<String, String> out = AuditRedactor.redact(e).getRequest().headers();
        assertEquals("Bearer ***", out.get("Authorization"));
        assertEquals("Basic ***", out.get("proxy-authorization"));
        assertEquals("***", out.get("Cookie"));
        assertEquals("application/json", out.get("Content-Type"));
    }

    @Test
    void hidesSecretKeysAtAnyDepth() {
        Map<String, Object> body = Map.of(
                "access_token", "tok-1",
                "nested", Map.of("client_secret", "sec-2", "list", List.of(Map.of("apiKey", "key-3", "Password", "pw-4"))),
                "Key", "webhook-5",
                "amount", 1000);
        PaymentAuditEntry e = new PaymentAuditEntry(AuditDirection.OUTBOUND, AuditKind.VIVA_TOKEN)
                .response(new PaymentAuditEntry.Response(200, null, body));

        String out = String.valueOf(AuditRedactor.redact(e).getResponse().body());
        for (String secret : List.of("tok-1", "sec-2", "key-3", "pw-4", "webhook-5")) {
            assertFalse(out.contains(secret), secret + " στο " + out);
        }
        assertTrue(out.contains("amount=1000"));
    }

    @Test
    void hidesSecretsInPlainTextAndUrls() {
        assertEquals("grant_type=client_credentials&client_secret=***",
                AuditRedactor.text("grant_type=client_credentials&client_secret=abc"));
        assertEquals("{\"access_token\": ***, \"x\": 1}", AuditRedactor.text("{\"access_token\": \"abc\", \"x\": 1}"));
        assertEquals("https://x/api?apikey=***&y=2", AuditRedactor.text("https://x/api?apikey=s3cr3t&y=2"));
    }
}
