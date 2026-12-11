package gr.team.app.repository;

import gr.team.app.model.LineupEntry;
import gr.team.app.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LineupEntryRepository extends JpaRepository<LineupEntry, String> {

    boolean existsByPlayer(Player player);
}
