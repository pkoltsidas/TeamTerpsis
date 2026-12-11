package gr.team.app.repository;

import gr.team.app.model.Announcement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnnouncementRepository extends JpaRepository<Announcement, String> {

    /** Καρφιτσωμένες πρώτες, μετά από τη νεότερη στην παλαιότερη. */
    List<Announcement> findAllByOrderByPinnedDescCreatedAtDesc();

    List<Announcement> findTop3ByOrderByPinnedDescCreatedAtDesc();
}
