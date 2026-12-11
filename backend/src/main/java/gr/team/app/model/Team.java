package gr.team.app.model;

import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

/** Κάθε ομάδα της κατηγορίας. Χρειάζονται όλες για να βγει η βαθμολογία. */
@Entity
@Table(name = "teams")
public class Team {

    @Id
    @RandomId(prefix = "TM")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @Column(nullable = false, unique = true)
    private String name;

    private String logoUrl;

    /** true μόνο για τη δική μας ομάδα (για επισήμανση στη βαθμολογία). */
    private boolean ourTeam = false;

    protected Team() { }

    public Team(String name, boolean ourTeam) {
        this.name = name;
        this.ourTeam = ourTeam;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }
    public boolean isOurTeam() { return ourTeam; }
    public void setOurTeam(boolean ourTeam) { this.ourTeam = ourTeam; }
}
