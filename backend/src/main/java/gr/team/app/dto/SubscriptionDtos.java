package gr.team.app.dto;

import gr.team.app.model.Payment;
import gr.team.app.enums.PaymentMethod;
import gr.team.app.enums.PaymentStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Ποσά πάντα σε λεπτά του ευρώ (1000 = 10,00 €). */
public final class SubscriptionDtos {

    private SubscriptionDtos() { }

    /** Μία ολοκληρωμένη πληρωμή (PAID), ή ακυρωμένη (REFUNDED) στη λίστα του admin. */
    public record PaymentResponse(String id, String userId, String userName, String userEmail, int amountCents, int months,
                                  PaymentMethod method, PaymentStatus status, LocalDate periodStart, LocalDate periodEnd,
                                  Instant paidAt, Instant refundedAt, String note) {
        public static PaymentResponse from(Payment p) {
            return new PaymentResponse(p.getId(), p.getUserId(), p.getUserName(), p.getUserEmail(), p.getAmountCents(),
                    p.getMonths(), p.getMethod(), p.getStatus(), p.getPeriodStart(), p.getPeriodEnd(), p.getPaidAt(),
                    p.getRefundedAt(), p.getNote());
        }
    }

    /**
     * Η συνδρομή μου. paidUntil: η τελευταία μέρα που καλύπτεται (null = δεν έχει πληρώσει ποτέ).
     * cardPayments: αν είναι ενεργή η πληρωμή με κάρτα (Viva).
     */
    public record MySubscription(int monthlyAmountCents, LocalDate paidUntil, boolean active, boolean cardPayments,
                                 List<PaymentResponse> payments) { }

    public record CheckoutResponse(String checkoutUrl) { }

    /** Το ?t= που βάζει η Viva στο Success URL. */
    public record ConfirmRequest(@NotBlank @Size(max = 64) String transactionId) { }

    // ---------- Admin ----------

    public record MemberStatus(String userId, String fullName, String email, LocalDate paidUntil, boolean active) { }

    public record AdminOverview(int monthlyAmountCents, boolean cardPayments, List<MemberStatus> members,
                                List<PaymentResponse> payments) { }

    /** Από 1,00 € έως 1.000,00 €. */
    public record SettingsRequest(@Min(100) @Max(100_000) int monthlyAmountCents) { }

    /** Χειροκίνητη καταχώρηση (μετρητά, έμβασμα): 1 έως 12 μήνες. */
    public record ManualPaymentRequest(@Min(1) @Max(12) int months, @Size(max = 200) String note,
                                       /** Ο κωδικός μέλους που δίνει ο χρήστης: επιβεβαιώνει ότι πληρώνει για τον σωστό λογαριασμό. */
                                       @Size(max = 20) String memberCode) { }
}
