package gr.team.app.model;

public enum Position {
    GOALKEEPER("Τερματοφύλακας"),
    DEFENDER("Αμυντικός"),
    MIDFIELDER("Μέσος"),
    FORWARD("Επιθετικός");

    private final String label;

    Position(String label) { this.label = label; }

    public String getLabel() { return label; }
}
