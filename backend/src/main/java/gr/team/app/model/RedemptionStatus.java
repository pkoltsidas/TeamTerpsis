package gr.team.app.model;

/**
 * PENDING: ο χρήστης ζήτησε το δώρο, οι πόντοι είναι δεσμευμένοι αλλά δεν έχουν αφαιρεθεί.
 * COMPLETED: ο admin το παρέδωσε και αφαίρεσε τους πόντους. REJECTED: ο admin το απέρριψε.
 * CANCELLED: ο χρήστης το ακύρωσε πριν το δει ο admin.
 */
public enum RedemptionStatus {
    PENDING,
    COMPLETED,
    REJECTED,
    CANCELLED
}
