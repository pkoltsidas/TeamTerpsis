package gr.team.app.model;

import gr.team.app.enums.PaymentMethod;
import gr.team.app.enums.PaymentStatus;
import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Μία πληρωμή συνδρομής (ένας ή περισσότεροι μήνες).
 * Ο χρήστης κρατιέται ως id + όνομα/email τη στιγμή της πληρωμής, χωρίς foreign key:
 * αν σβηστεί ο λογαριασμός, το ιστορικό πληρωμών μένει για το ταμείο του συλλόγου.
 */
@Entity
@Table(name = "payments", indexes = @Index(name = "ix_payments_user", columnList = "userId"))
public class Payment {

    @Id
    @RandomId(prefix = "PY")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @Column(nullable = false, length = RandomIdGenerator.LENGTH)
    private String userId;

    @Column(nullable = false)
    private String userName;

    @Column(nullable = false)
    private String userEmail;

    /** Σε λεπτά του ευρώ (1000 = 10,00 €), για να μην υπάρχουν στρογγυλοποιήσεις. */
    @Column(nullable = false)
    private int amountCents;

    @Column(nullable = false)
    private int months;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    /** Ο κωδικός παραγγελίας της Viva (μόνο για VIVA). */
    @Column(unique = true)
    private Long orderCode;

    /** Το transaction της Viva που την ολοκλήρωσε (μόνο για VIVA). */
    private String transactionId;

    /** Η περίοδος που καλύπτει: ορίζεται όταν γίνει PAID. */
    private LocalDate periodStart;
    private LocalDate periodEnd;

    /** Σημείωση του admin για χειροκίνητη καταχώρηση (π.χ. «μετρητά στην προπόνηση»). */
    @Column(length = 200)
    private String note;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant paidAt;

    /** Πότε την ακύρωσε ο admin (μόνο για REFUNDED). */
    private Instant refundedAt;

    protected Payment() { }

    public Payment(AppUser user, int amountCents, int months, PaymentMethod method) {
        this.userId = user.getId();
        this.userName = user.getFullName();
        this.userEmail = user.getEmail();
        this.amountCents = amountCents;
        this.months = months;
        this.method = method;
        this.status = PaymentStatus.PENDING;
    }

    public void markPaid(String transactionId, LocalDate start, LocalDate end) {
        this.status = PaymentStatus.PAID;
        this.transactionId = transactionId;
        this.periodStart = start;
        this.periodEnd = end;
        this.paidAt = Instant.now();
    }

    /** Ακύρωση από τον admin: η περίοδος μένει για το ιστορικό, αλλά δεν μετράει πια στο paidUntil. */
    public void markRefunded() {
        this.status = PaymentStatus.REFUNDED;
        this.refundedAt = Instant.now();
    }

    public boolean isPaid() { return status == PaymentStatus.PAID; }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getUserName() { return userName; }
    public String getUserEmail() { return userEmail; }
    public int getAmountCents() { return amountCents; }
    public int getMonths() { return months; }
    public PaymentMethod getMethod() { return method; }
    public PaymentStatus getStatus() { return status; }
    public Long getOrderCode() { return orderCode; }
    public void setOrderCode(Long orderCode) { this.orderCode = orderCode; }
    public String getTransactionId() { return transactionId; }
    public LocalDate getPeriodStart() { return periodStart; }
    public LocalDate getPeriodEnd() { return periodEnd; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPaidAt() { return paidAt; }
    public Instant getRefundedAt() { return refundedAt; }
}
