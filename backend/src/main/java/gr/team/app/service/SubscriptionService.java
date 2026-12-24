package gr.team.app.service;

import gr.team.app.enums.AuditDirection;
import gr.team.app.enums.AuditKind;
import gr.team.app.audit.PaymentAudit;
import gr.team.app.audit.PaymentAuditEntry;
import gr.team.app.audit.PaymentMdc;
import gr.team.app.dto.SubscriptionDtos.AdminOverview;
import gr.team.app.dto.SubscriptionDtos.CheckoutResponse;
import gr.team.app.dto.SubscriptionDtos.MemberStatus;
import gr.team.app.dto.SubscriptionDtos.MySubscription;
import gr.team.app.dto.SubscriptionDtos.PaymentResponse;
import gr.team.app.exception.ConflictException;
import gr.team.app.exception.NotFoundException;
import gr.team.app.exception.ServiceUnavailableException;
import gr.team.app.model.AppUser;
import gr.team.app.model.Payment;
import gr.team.app.enums.PaymentMethod;
import gr.team.app.enums.PaymentStatus;
import gr.team.app.model.SubscriptionSettings;
import gr.team.app.payment.VivaClient;
import gr.team.app.payment.VivaClient.VivaTransaction;
import gr.team.app.repository.AppUserRepository;
import gr.team.app.repository.PaymentRepository;
import gr.team.app.repository.SubscriptionSettingsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Μηνιαία συνδρομή μελών.
 * <p>
 * Κάθε πληρωμή προσθέτει μήνες στο τέλος της τρέχουσας συνδρομής (ή από σήμερα, αν έχει λήξει),
 * οπότε όποιος πληρώνει νωρίς δεν χάνει μέρες. paidUntil = η τελευταία μέρα που καλύπτεται.
 */
@Service
@Transactional(readOnly = true)
public class SubscriptionService {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionService.class);

    /** Οι ημερομηνίες μετράνε με την ώρα Ελλάδας, όχι του server. */
    private static final ZoneId ZONE = ZoneId.of("Europe/Athens");

    /** Πόσες πρόσφατες πληρωμές βλέπει ο admin. */
    private static final int RECENT_PAYMENTS = 200;

    private final PaymentRepository payments;
    private final SubscriptionSettingsRepository settings;
    private final AppUserRepository users;
    private final VivaClient viva;
    private final RewardService rewards;
    private final PaymentAudit audit;
    private final int defaultAmountCents;
    private final Clock clock;

    public SubscriptionService(PaymentRepository payments, SubscriptionSettingsRepository settings, AppUserRepository users,
                               VivaClient viva, RewardService rewards, PaymentAudit audit,
                               @Value("${app.subscription.default-amount-cents:1000}") int defaultAmountCents) {
        this.payments = payments;
        this.settings = settings;
        this.users = users;
        this.viva = viva;
        this.rewards = rewards;
        this.audit = audit;
        this.defaultAmountCents = defaultAmountCents;
        this.clock = Clock.system(ZONE);
    }

    // ---------- Ο χρήστης ----------

    public MySubscription mine(String email) {
        AppUser u = user(email);
        LocalDate until = payments.paidUntil(u.getId()).orElse(null);
        List<PaymentResponse> history = payments.findByUserIdAndStatusOrderByPaidAtDesc(u.getId(), PaymentStatus.PAID)
                .stream().map(PaymentResponse::from).toList();
        return new MySubscription(monthlyAmountCents(), until, isActive(until), viva.isConfigured(), history);
    }

    /** Ένας μήνας με κάρτα: φτιάχνει παραγγελία στη Viva και επιστρέφει πού να πάει ο χρήστης. */
    @Transactional
    public CheckoutResponse checkout(String email) {
        AppUser u = user(email);
        if (!viva.isConfigured()) throw new IllegalArgumentException("Οι πληρωμές με κάρτα δεν είναι ενεργές ακόμα");
        Payment p = payments.save(new Payment(u, monthlyAmountCents(), 1, PaymentMethod.VIVA));
        PaymentMdc.payment(p);
        audit.save(audit.start(AuditDirection.INTERNAL, AuditKind.CHECKOUT_STARTED)
                .detail("amountCents", p.getAmountCents()).detail("months", p.getMonths()));
        PaymentAudit.PAYMENTS.info("Νέα πληρωμή με κάρτα {} ({} λεπτά) για {}", p.getId(), p.getAmountCents(), u.getEmail());
        // Αν η Viva αποτύχει, το rollback σβήνει και την πληρωμή που μόλις φτιάχτηκε.
        long orderCode = viva.createOrder(p.getAmountCents(), u.getEmail(), u.getFullName(),
                "Μηνιαία συνδρομή μέλους", p.getId());
        p.setOrderCode(orderCode);
        PaymentMdc.orderCode(orderCode);
        PaymentAudit.PAYMENTS.info("Παραγγελία Viva {} για την πληρωμή {}", orderCode, p.getId());
        return new CheckoutResponse(viva.checkoutUrl(orderCode));
    }

    /** Ο χρήστης γύρισε από τη Viva με ?t=<transactionId>: ελέγχουμε με τη Viva και ενημερώνουμε τη συνδρομή. */
    @Transactional
    public MySubscription confirm(String email, String transactionId) {
        PaymentMdc.userEmail(email);
        PaymentMdc.transactionId(transactionId);
        // Καταγράφεται πρώτη· το αποτέλεσμα (outcome) μπαίνει στο τέλος
        PaymentAuditEntry ret = audit.start(AuditDirection.INBOUND, AuditKind.USER_RETURN)
                .request(new PaymentAuditEntry.Request("POST", "/api/me/subscription/confirm", null,
                        Map.of("transactionId", transactionId)));
        audit.save(ret);
        try {
            VivaTransaction tx = viva.transaction(transactionId).orElse(null);
            if (tx == null) {
                ret.outcome(Outcome.NOT_FOUND.name());
                throw new IllegalArgumentException("Η πληρωμή δεν βρέθηκε");
            }
            PaymentMdc.orderCode(tx.orderCode());
            if (!tx.isPaid()) {
                ret.outcome(Outcome.NOT_PAID.name()).detail("vivaStatus", tx.statusId());
                throw new IllegalArgumentException("Η πληρωμή δεν ολοκληρώθηκε");
            }
            Outcome outcome = complete(tx);
            ret.outcome(outcome.name());
            if (outcome == Outcome.AMOUNT_MISMATCH) {
                throw new IllegalArgumentException("Το ποσό της πληρωμής δεν ταιριάζει. Επικοινώνησε με τον σύλλογο.");
            }
            return mine(email);
        } catch (RuntimeException e) {
            if (ret.getOutcome() == null) ret.outcome(Outcome.ERROR.name()).error(e);
            throw e;
        }
    }

    /**
     * Από το webhook της Viva. Ό,τι δεν είναι δικό μας ή δεν έχει ολοκληρωθεί αγνοείται.
     * Δεν πετάει σφάλμα για λάθος ποσό: η απάντηση θα ήταν 400 και η Viva θα ξανάστελνε το ίδιο webhook.
     * Επιστρέφει τι αποφασίστηκε (για το audit).
     */
    @Transactional
    public Outcome completeFromWebhook(String transactionId) {
        PaymentMdc.transactionId(transactionId);
        VivaTransaction tx = viva.transaction(transactionId).orElse(null);
        if (tx == null) return Outcome.NOT_FOUND;
        PaymentMdc.orderCode(tx.orderCode());
        if (!tx.isPaid()) return Outcome.NOT_PAID;
        return complete(tx);
    }

    /** Τι έγινε με μια επιβεβαίωση πληρωμής (επιστροφή χρήστη ή webhook). */
    public enum Outcome {
        /** Καταχωρήθηκε τώρα. */
        COMPLETED,
        /** Είχε ήδη καταχωρηθεί (π.χ. το webhook ήρθε μετά την επιστροφή του χρήστη). */
        ALREADY_PAID,
        /** Ο admin την έχει ακυρώσει: δεν ξαναμετράει. */
        ALREADY_REFUNDED,
        /** Άλλο ποσό από της παραγγελίας: δεν καταχωρήθηκε. */
        AMOUNT_MISMATCH,
        /** Η παραγγελία δεν είναι δική μας. */
        UNKNOWN_ORDER,
        /** Η Viva δεν ξέρει το transaction. */
        NOT_FOUND,
        /** Η Viva λέει ότι δεν ολοκληρώθηκε. */
        NOT_PAID,
        /** Σφάλμα (π.χ. η Viva δεν απάντησε). */
        ERROR
    }

    // ---------- Admin ----------

    public AdminOverview overview() {
        Map<String, LocalDate> until = new HashMap<>();
        for (Object[] row : payments.paidUntilPerUser()) until.put((String) row[0], (LocalDate) row[1]);
        List<MemberStatus> members = users.findAllByOrderByCreatedAtDesc().stream()
                .filter(u -> !u.isAdmin())
                .map(u -> {
                    LocalDate d = until.get(u.getId());
                    return new MemberStatus(u.getId(), u.getFullName(), u.getEmail(), d, isActive(d));
                })
                .toList();
        List<PaymentResponse> recent = payments.findByStatusInOrderByPaidAtDesc(
                        List.of(PaymentStatus.PAID, PaymentStatus.REFUNDED), PageRequest.of(0, RECENT_PAYMENTS))
                .stream().map(PaymentResponse::from).toList();
        return new AdminOverview(monthlyAmountCents(), viva.isConfigured(), members, recent);
    }

    /** Νέο μηνιαίο ποσό: ισχύει για τις επόμενες πληρωμές, όχι για όσες έχουν ήδη γίνει. */
    @Transactional
    public AdminOverview updateAmount(int monthlyAmountCents) {
        settings.findById(SubscriptionSettings.SINGLETON_ID).ifPresentOrElse(
                s -> s.setMonthlyAmountCents(monthlyAmountCents),
                () -> settings.save(new SubscriptionSettings(monthlyAmountCents)));
        return overview();
    }

    /** Μετρητά ή έμβασμα: ο admin καταχωρεί μήνες για ένα μέλος, αφού ελέγξει τον κωδικό μέλους του. */
    @Transactional
    public AdminOverview addManual(String userId, int months, String note, String memberCode) {
        AppUser u = users.findById(userId).orElseThrow(() -> new NotFoundException("Ο χρήστης " + userId + " δεν βρέθηκε"));
        MemberCodeService.verify(u, memberCode);
        Payment p = new Payment(u, monthlyAmountCents() * months, months, PaymentMethod.MANUAL);
        p.setNote(note == null || note.isBlank() ? null : note.trim());
        boolean onTime = extend(p, null);
        payments.save(p);
        rewards.onPaymentCompleted(p, onTime);
        PaymentMdc.payment(p);
        audit.save(audit.start(AuditDirection.INTERNAL, AuditKind.ADMIN_MANUAL).outcome("PAID")
                .detail("amountCents", p.getAmountCents()).detail("months", months).detail("note", p.getNote())
                .detail("periodStart", String.valueOf(p.getPeriodStart())).detail("periodEnd", String.valueOf(p.getPeriodEnd()))
                .detail("onTime", onTime));
        return overview();
    }

    /**
     * Ακύρωση πληρωμής (για επιστροφή χρημάτων): δεν μετράει πια στη συνδρομή και φεύγουν οι πόντοι που έδωσε.
     * Τα χρήματα επιστρέφονται χωριστά, από τη Viva (ή χέρι με χέρι για τα μετρητά).
     */
    @Transactional
    public AdminOverview refund(String paymentId) {
        Payment p = payments.lockById(paymentId)
                .orElseThrow(() -> new NotFoundException("Η πληρωμή " + paymentId + " δεν βρέθηκε"));
        if (p.getStatus() == PaymentStatus.REFUNDED) throw new ConflictException("Η πληρωμή έχει ήδη ακυρωθεί");
        if (!p.isPaid()) throw new ConflictException("Ακυρώνονται μόνο ολοκληρωμένες πληρωμές");
        p.markRefunded();
        int points = rewards.onPaymentRefunded(p);
        PaymentMdc.payment(p);
        audit.save(audit.start(AuditDirection.INTERNAL, AuditKind.ADMIN_REFUND).outcome("REFUNDED")
                .detail("amountCents", p.getAmountCents()).detail("method", p.getMethod().name())
                .detail("pointsRemoved", points));
        log.info("Συνδρομή: ακύρωση πληρωμής {} ({}, {} λεπτά)", p.getId(), p.getUserEmail(), p.getAmountCents());
        return overview();
    }

    /** Το ιστορικό (audit) μιας πληρωμής, με χρονική σειρά. */
    public List<PaymentAuditEntry> audit(String paymentId) {
        if (!payments.existsById(paymentId)) throw new NotFoundException("Η πληρωμή " + paymentId + " δεν βρέθηκε");
        try {
            return audit.history(paymentId);
        } catch (DataAccessException e) {
            log.warn("Audit πληρωμών: η Mongo δεν απάντησε ({})", e.toString());
            throw new ServiceUnavailableException("Το ιστορικό πληρωμών δεν είναι διαθέσιμο αυτή τη στιγμή. Δοκίμασε σε λίγο.");
        }
    }

    // ---------- Βοηθητικά ----------

    /**
     * Ίδιο αποτέλεσμα όσες φορές κι αν κληθεί για το ίδιο transaction (επιστροφή χρήστη + webhook).
     * Δεν πετάει σφάλμα για λάθος ποσό: αποφασίζει ο καλών (ο χρήστης παίρνει μήνυμα, το webhook όχι).
     */
    private Outcome complete(VivaTransaction tx) {
        Optional<Payment> found = payments.lockByOrderCode(tx.orderCode());
        if (found.isEmpty()) {
            log.warn("Πληρωμή Viva για άγνωστη παραγγελία {} (transaction {})", tx.orderCode(), tx.id());
            return Outcome.UNKNOWN_ORDER;
        }
        Payment p = found.get();
        PaymentMdc.payment(p);
        // Ήδη πληρωμένη, ή ακυρωμένη από τον admin: δεν ξαναμετράει
        if (p.getStatus() == PaymentStatus.PAID) return Outcome.ALREADY_PAID;
        if (p.getStatus() == PaymentStatus.REFUNDED) return Outcome.ALREADY_REFUNDED;
        if (tx.amountCents() != p.getAmountCents()) {
            log.error("Πληρωμή Viva {} με ποσό {} αντί για {}: δεν καταχωρήθηκε", tx.id(), tx.amountCents(), p.getAmountCents());
            audit.save(audit.start(AuditDirection.INTERNAL, AuditKind.AMOUNT_MISMATCH).outcome("REJECTED")
                    .detail("expectedCents", p.getAmountCents()).detail("chargedCents", tx.amountCents()));
            return Outcome.AMOUNT_MISMATCH;
        }
        boolean onTime = extend(p, tx.id());
        rewards.onPaymentCompleted(p, onTime);
        PaymentMdc.payment(p);
        audit.save(audit.start(AuditDirection.INTERNAL, AuditKind.PAYMENT_COMPLETED).outcome("PAID")
                .detail("amountCents", p.getAmountCents())
                .detail("periodStart", String.valueOf(p.getPeriodStart())).detail("periodEnd", String.valueOf(p.getPeriodEnd()))
                .detail("onTime", onTime));
        log.info("Συνδρομή: πληρωμή {} ({}) έως {}", p.getId(), p.getUserEmail(), p.getPeriodEnd());
        return Outcome.COMPLETED;
    }

    /**
     * Οι μήνες ξεκινούν μετά την τρέχουσα συνδρομή, ή από σήμερα αν έχει λήξει.
     * Επιστρέφει αν η πληρωμή έγινε στην ώρα της (πριν λήξει η συνδρομή, ή είναι η πρώτη): κερδίζει πόντους.
     */
    private boolean extend(Payment p, String transactionId) {
        LocalDate today = LocalDate.now(clock);
        LocalDate until = payments.paidUntil(p.getUserId()).orElse(null);
        boolean onTime = until == null || !until.isBefore(today);
        LocalDate start = until != null && !until.isBefore(today) ? until.plusDays(1) : today;
        p.markPaid(transactionId, start, start.plusMonths(p.getMonths()).minusDays(1));
        return onTime;
    }

    private boolean isActive(LocalDate paidUntil) {
        return paidUntil != null && !paidUntil.isBefore(LocalDate.now(clock));
    }

    private int monthlyAmountCents() {
        return settings.findById(SubscriptionSettings.SINGLETON_ID)
                .map(SubscriptionSettings::getMonthlyAmountCents)
                .orElse(defaultAmountCents);
    }

    private AppUser user(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow(() -> new NotFoundException("Ο χρήστης δεν βρέθηκε"));
    }
}
