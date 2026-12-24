package gr.team.app.enums;

/** Ρόλοι του τεχνικού επιτελείου, με τη σειρά που εμφανίζονται. */
public enum StaffRole {
    HEAD_COACH("Προπονητής"),
    FITNESS_COACH("Γυμναστής"),
    DOCTOR("Ιατρός");

    private final String label;

    StaffRole(String label) { this.label = label; }

    public String getLabel() { return label; }
}
