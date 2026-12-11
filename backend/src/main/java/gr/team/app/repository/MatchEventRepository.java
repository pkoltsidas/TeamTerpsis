package gr.team.app.repository;

import gr.team.app.model.MatchEvent;
import gr.team.app.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchEventRepository extends JpaRepository<MatchEvent, String> {

    boolean existsByPlayerOrOtherPlayer(Player player, Player otherPlayer);
}
