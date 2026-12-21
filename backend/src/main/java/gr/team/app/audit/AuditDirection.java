package gr.team.app.audit;

/** OUTBOUND: εμείς → Viva. INBOUND: κάποιος → εμάς (webhook, επιστροφή χρήστη). INTERNAL: απόφαση του app. */
public enum AuditDirection {
    OUTBOUND,
    INBOUND,
    INTERNAL
}
