package gr.team.app.config;

import gr.team.app.model.Reward;
import gr.team.app.model.RewardSettings;
import gr.team.app.repository.RewardRepository;
import gr.team.app.repository.RewardSettingsRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Την πρώτη φορά (όταν δεν υπάρχουν ακόμα ρυθμίσεις πόντων) αποθηκεύει τις προεπιλογές και βάζει
 * δύο δώρα-παραδείγματα στον κατάλογο. Μετά δεν ξανατρέχει, ακόμα κι αν ο admin σβήσει τα δώρα.
 */
@Component
public class RewardSeeder implements ApplicationRunner {

    private final RewardSettingsRepository settings;
    private final RewardRepository rewards;

    public RewardSeeder(RewardSettingsRepository settings, RewardRepository rewards) {
        this.settings = settings;
        this.rewards = rewards;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (settings.existsById(RewardSettings.SINGLETON_ID)) return;
        settings.save(RewardSettings.defaults());
        if (rewards.count() == 0) {
            rewards.save(new Reward("Δωρεάν εισιτήριο αγώνα", "Ένα εισιτήριο για όποιον εντός έδρας αγώνα θέλεις.", 100));
            rewards.save(new Reward("Φανέλα της ομάδας για παιδί", "Επίσημη φανέλα της ομάδας σε παιδικό μέγεθος της επιλογής σου.", 500));
        }
    }
}
