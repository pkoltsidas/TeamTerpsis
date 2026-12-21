package gr.team.app.audit;

/** Τι καταγράφηκε. */
public enum AuditKind {
    /** OAuth token από τη Viva. */
    VIVA_TOKEN,
    /** Νέα παραγγελία στη Viva. */
    VIVA_CREATE_ORDER,
    /** Ερώτηση στη Viva για ένα transaction. */
    VIVA_GET_TRANSACTION,
    /** Το κλειδί για την επιβεβαίωση του webhook. */
    VIVA_WEBHOOK_KEY,
    /** Κάποια άλλη κλήση στη Viva (δεν θα έπρεπε να υπάρχει). */
    VIVA_OTHER,
    /** Η Viva επιβεβαιώνει το webhook URL (GET). */
    WEBHOOK_VERIFY,
    /** Webhook της Viva (POST), όπως ήρθε. */
    WEBHOOK_EVENT,
    /** Ο χρήστης γύρισε από τη Viva (Success URL → confirm). */
    USER_RETURN,
    /** Ο χρήστης ξεκίνησε πληρωμή με κάρτα. */
    CHECKOUT_STARTED,
    /** Η πληρωμή καταχωρήθηκε (PAID). */
    PAYMENT_COMPLETED,
    /** Η Viva χρέωσε άλλο ποσό από της παραγγελίας: δεν καταχωρήθηκε. */
    AMOUNT_MISMATCH,
    /** Ο admin καταχώρησε πληρωμή με μετρητά / έμβασμα. */
    ADMIN_MANUAL,
    /** Ο admin ακύρωσε πληρωμή (επιστροφή χρημάτων). */
    ADMIN_REFUND
}
