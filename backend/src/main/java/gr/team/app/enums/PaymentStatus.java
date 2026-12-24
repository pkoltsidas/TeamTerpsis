package gr.team.app.enums;

/**
 * PENDING: φτιάχτηκε παραγγελία στη Viva, ο χρήστης δεν έχει πληρώσει ακόμα. PAID: η πληρωμή επιβεβαιώθηκε.
 * REFUNDED: ο admin την ακύρωσε (επιστροφή χρημάτων): δεν μετράει πια στη συνδρομή.
 */
public enum PaymentStatus {
    PENDING,
    PAID,
    REFUNDED
}
