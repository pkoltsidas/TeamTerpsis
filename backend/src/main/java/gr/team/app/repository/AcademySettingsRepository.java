package gr.team.app.repository;

import gr.team.app.model.AcademySettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademySettingsRepository extends JpaRepository<AcademySettings, Long> {
}
