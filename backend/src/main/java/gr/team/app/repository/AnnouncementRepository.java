package gr.team.app.repository;

import gr.team.app.model.Announcement;
import gr.team.app.enums.NewsSection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnnouncementRepository extends JpaRepository<Announcement, String> {

    /** Καρφιτσωμένες πρώτες, μετά από τη νεότερη στην παλαιότερη (μόνο μίας ενότητας). */
    List<Announcement> findBySectionOrderByPinnedDescCreatedAtDesc(NewsSection section);

    List<Announcement> findTop3BySectionOrderByPinnedDescCreatedAtDesc(NewsSection section);
}
