package gr.team.app.repository;

import gr.team.app.model.Reward;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RewardRepository extends JpaRepository<Reward, String> {

    List<Reward> findAllByOrderByCostPointsAscNameAsc();

    List<Reward> findByActiveTrueOrderByCostPointsAscNameAsc();
}
