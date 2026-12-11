package gr.team.app.model;

import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

/**
 * Ένας δικός μας παίκτης στη σύνθεση (αποστολή) ενός αγώνα: βασικός ή στον πάγκο,
 * με τον αριθμό που φοράει σε αυτόν τον αγώνα (1–20, μοναδικός ανά αγώνα).
 */
@Entity
@Table(name = "lineup_entries", uniqueConstraints = {
        @UniqueConstraint(name = "uk_lineup_match_player", columnNames = {"match_id", "player_id"}),
        @UniqueConstraint(name = "uk_lineup_match_number", columnNames = {"match_id", "squad_number"})
})
public class LineupEntry {

    @Id
    @RandomId(prefix = "LU")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Match match;

    @ManyToOne(optional = false)
    private Player player;

    /** true = βασικός, false = αναπληρωματικός. */
    private boolean starter;

    /** Ο αριθμός στη φανέλα σε αυτόν τον αγώνα: 1–20. */
    @Column(name = "squad_number")
    private Integer number;

    protected LineupEntry() { }

    public LineupEntry(Match match, Player player, boolean starter, int number) {
        this.match = match;
        this.player = player;
        this.starter = starter;
        this.number = number;
    }

    public String getId() { return id; }
    public Match getMatch() { return match; }
    public Player getPlayer() { return player; }
    public boolean isStarter() { return starter; }
    public Integer getNumber() { return number; }
}
