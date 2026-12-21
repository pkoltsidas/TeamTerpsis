package gr.team.app.service;

import gr.team.app.dto.SubscriptionDtos.AdminOverview;
import gr.team.app.dto.SubscriptionDtos.CheckoutResponse;
import gr.team.app.dto.SubscriptionDtos.MemberStatus;
import gr.team.app.dto.SubscriptionDtos.MySubscription;
import gr.team.app.dto.SubscriptionDtos.PaymentResponse;
import gr.team.app.exception.NotFoundException;
import gr.team.app.model.AppUser;
import gr.team.app.model.Payment;
import gr.team.app.model.PaymentMethod;
import gr.team.app.model.PaymentStatus;
import gr.team.app.model.SubscriptionSettings;
import gr.team.app.payment.VivaClient;
import gr.team.app.payment.VivaClient.VivaTransaction;
import gr.team.app.repository.AppUserRepository;
import gr.team.app.repository.PaymentRepository;
import gr.team.app.repository.SubscriptionSettingsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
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
    private final int defaultAmountCents;
    private final Clock clock;

    public SubscriptionService(PaymentRepository payments, SubscriptionSettingsRepository settings, AppUserRepository users,
                               VivaClient viva, RewardService rewards,
                               @Value("${app.subscription.default-amount-cents:1000}") int defaultAmountCents) {
        this.payments = payments;
        this.settings = settings;
        this.users = users;
        this.viva = viva;
        this.rewards = rewards;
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
        // Αν η Viva αποτύχει, το rollback σβήνει και την πληρωμή που μόλις φτιάχτηκε.
        long orderCode = viva.createOrder(p.getAmountCents(), u.getEmail(), u.getFullName(),
                "Μηνιαία συνδρομή μέλους", p.getId());
        p.setOrderCode(orderCode);
        return new CheckoutResponse(viva.checkoutUrl(orderCode));
    }

    /** Ο χρήστης γύρισε από τη Viva με ?t=<transactionId>: ελέγχουμε με τη Viva και ενημερώνουμε τη συνδρομή. */
    @Transactional
    public MySubscription confirm(String email, String transactionId) {
        VivaTransaction tx = viva.transaction(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Η πληρωμή δεν βρέθηκε"));
        if (!tx.isPaid()) throw new IllegalArgumentException("Η πληρωμή δεν ολοκληρώθηκε");
        complete(tx);
        return mine(email);
    }

    /** Από το webhook της Viva. Ό,τι δεν είναι δικό μας ή δεν έχει ολοκληρωθεί αγνοείται. */
    @Transactional
    public void completeFromWebhook(String transactionId) {
        viva.transaction(transactionId).filter(VivaTransaction::isPaid).ifPresent(this::complete);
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
        List<PaymentResponse> recent = payments.findByStatusOrderByPaidAtDesc(PaymentStatus.PAID, PageRequest.of(0, RECENT_PAYMENTS))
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

    /** Μετρητά ή έμβασμα: ο admin καταχωρεί μήνες για ένα μέλος. */
    @Transactional
    public AdminOverview addManual(String userId, int months, String note) {
        AppUser u = users.findById(userId).orElseThrow(() -> new NotFoundException("Ο χρήστης " + userId + " δεν βρέθηκε"));
        Payment p = new Payment(u, monthlyAmountCents() * months, months, PaymentMethod.MANUAL);
        p.setNote(note == null || note.isBlank() ? null : note.trim());
        boolean onTime = extend(p, null);
        payments.save(p);
        rewards.onPaymentCompleted(p, onTime);
        return overview();
    }

    // ---------- Βοηθητικά ----------

    /** Ίδιο αποτέλεσμα όσες φορές κι αν κληθεί για το ίδιο transaction (επιστροφή χρήστη + webhook). */
    private void complete(VivaTransaction tx) {
        Optional<Payment> found = payments.lockByOrderCode(tx.orderCode());
        if (found.isEmpty()) {
            log.warn("Πληρωμή Viva για άγνωστη παραγγελία {} (transaction {})", tx.orderCode(), tx.id());
            return;
        }
        Payment p = found.get();
        if (p.isPaid()) return;
        if (tx.amountCents() != p.getAmountCents()) {
            log.error("Πληρωμή Viva {} με ποσό {} αντί για {}: δεν καταχωρήθηκε", tx.id(), tx.amountCents(), p.getAmountCents());
            throw new IllegalArgumentException("Το ποσό της πληρωμής δεν ταιριάζει. Επικοινώνησε με τον σύλλογο.");
        }
        rewards.onPaymentCompleted(p, extend(p, tx.id()));
        log.info("Συνδρομή: πληρωμή {} ({}) έως {}", p.getId(), p.getUserEmail(), p.getPeriodEnd());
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
