package gr.team.app.audit;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Γύρω από κάθε αίτημα: νέο correlationId (στο MDC και στο header X-Correlation-Id), και στο τέλος
 * στέλνει τις εγγραφές του audit που μάζεψε το αίτημα (μετά το commit). Πρώτο απ' όλα τα filters.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class PaymentAuditFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Correlation-Id";

    private final PaymentAudit audit;

    public PaymentAuditFilter(PaymentAudit audit) {
        this.audit = audit;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        MDC.put(PaymentMdc.CORRELATION_ID, UUID.randomUUID().toString());
        response.setHeader(HEADER, MDC.get(PaymentMdc.CORRELATION_ID));
        audit.begin();
        try {
            chain.doFilter(request, response);
        } finally {
            audit.flush();
            PaymentMdc.clear();
        }
    }
}
