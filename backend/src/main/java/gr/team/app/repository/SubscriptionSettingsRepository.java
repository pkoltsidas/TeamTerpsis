package gr.team.app.repository;

import gr.team.app.model.SubscriptionSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionSettingsRepository extends JpaRepository<SubscriptionSettings, Long> {
}
