package gr.team.app.enums;

/** OUTBOUND: εμείς → Viva. INBOUND: κάποιος → εμάς (webhook, επιστροφή χρήστη). INTERNAL: απόφαση του app. */
public enum AuditDirection {
    OUTBOUND,
    INBOUND,
    INTERNAL
}
