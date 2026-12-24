package gr.team.app.enums;

/** Τι συνέβη σε ένα λεπτό του αγώνα. */
public enum MatchEventType {
    GOAL("Γκολ", true),
    PENALTY_GOAL("Γκολ με πέναλτι", true),
    /** Αυτογκόλ: η ομάδα του γεγονότος είναι αυτή που ΠΑΙΡΝΕΙ το γκολ, ο παίκτης είναι του αντιπάλου. */
    OWN_GOAL("Αυτογκόλ", true),
    YELLOW_CARD("Κίτρινη κάρτα", false),
    RED_CARD("Κόκκινη κάρτα", false),
    /** Αλλαγή: player = αυτός που μπαίνει, otherPlayer = αυτός που βγαίνει. */
    SUBSTITUTION("Αλλαγή", false),
    /** Ο τερματοφύλακας (player) της ομάδας του γεγονότος απέκρουσε πέναλτι. */
    PENALTY_SAVED("Απόκρουση πέναλτι", false);

    private final String label;
    private final boolean goal;

    MatchEventType(String label, boolean goal) {
        this.label = label;
        this.goal = goal;
    }

    public String getLabel() { return label; }
    public boolean isGoal() { return goal; }
}
