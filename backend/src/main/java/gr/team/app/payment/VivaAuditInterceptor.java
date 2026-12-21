package gr.team.app.payment;

import gr.team.app.audit.AuditDirection;
import gr.team.app.audit.AuditKind;
import gr.team.app.audit.PaymentAudit;
import gr.team.app.audit.PaymentAuditEntry;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.util.StreamUtils;

import java.io.IOException;

/**
 * Καταγράφει αυτόματα κάθε κλήση του VivaClient: αίτημα, απάντηση (status, headers, body), χρόνο, σφάλμα.
 * Το body της απάντησης διαβάζεται εδώ και ξαναδιαβάζεται από τον VivaClient, γιατί ο RestClient έχει
 * BufferingClientHttpRequestFactory. Τα μυστικά (token, client secret) τα κρύβει ο AuditRedactor.
 * Ό,τι κι αν συμβεί στην καταγραφή, η κλήση στη Viva συνεχίζει κανονικά.
 */
class VivaAuditInterceptor implements ClientHttpRequestInterceptor {

    private final PaymentAudit audit;

    VivaAuditInterceptor(PaymentAudit audit) {
        this.audit = audit;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
        long started = System.nanoTime();
        PaymentAuditEntry entry = begin(request, body);
        try {
            ClientHttpResponse response = execution.execute(request, body);
            if (entry != null) complete(entry, response, started);
            return response;
        } catch (IOException | RuntimeException e) {
            if (entry != null) {
                entry.durationMs(elapsedMs(started)).error(e);
                audit.save(entry);
            }
            throw e;
        }
    }

    private PaymentAuditEntry begin(HttpRequest request, byte[] body) {
        try {
            String contentType = request.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE);
            return audit.start(AuditDirection.OUTBOUND, kind(request.getURI().getPath()))
                    .request(new PaymentAuditEntry.Request(request.getMethod().name(), request.getURI().toString(),
                            PaymentAudit.headers(request.getHeaders()), audit.body(body, contentType)));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void complete(PaymentAuditEntry entry, ClientHttpResponse response, long started) {
        try {
            byte[] bytes;
            try {
                bytes = StreamUtils.copyToByteArray(response.getBody());
            } catch (IOException e) {
                bytes = null;
            }
            String contentType = response.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE);
            entry.response(new PaymentAuditEntry.Response(response.getStatusCode().value(),
                            PaymentAudit.headers(response.getHeaders()), audit.body(bytes, contentType)))
                    .durationMs(elapsedMs(started));
            audit.save(entry);
        } catch (IOException | RuntimeException ignored) {
            // η καταγραφή δεν σταματάει την πληρωμή
        }
    }

    private static AuditKind kind(String path) {
        if (path.endsWith("/connect/token")) return AuditKind.VIVA_TOKEN;
        if (path.startsWith("/checkout/v2/orders")) return AuditKind.VIVA_CREATE_ORDER;
        if (path.startsWith("/checkout/v2/transactions/")) return AuditKind.VIVA_GET_TRANSACTION;
        if (path.startsWith("/api/messages/config/token")) return AuditKind.VIVA_WEBHOOK_KEY;
        return AuditKind.VIVA_OTHER;
    }

    private static long elapsedMs(long started) {
        return (System.nanoTime() - started) / 1_000_000;
    }
}
