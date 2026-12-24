package gr.team.app.config;

import gr.team.app.model.AppUser;
import gr.team.app.repository.AppUserRepository;
import gr.team.app.service.MemberCodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Στην εκκίνηση: όσοι λογαριασμοί δεν έχουν κωδικό μέλους (εγγράφηκαν πριν υπάρξει) παίρνουν έναν. */
@Component
public class MemberCodeBackfill implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MemberCodeBackfill.class);

    private final AppUserRepository users;
    private final MemberCodeService codes;

    public MemberCodeBackfill(AppUserRepository users, MemberCodeService codes) {
        this.users = users;
        this.codes = codes;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<AppUser> missing = users.findByMemberCodeIsNull();
        for (AppUser u : missing) {
            u.setMemberCode(codes.unusedCode());
            users.flush(); // ώστε ο έλεγχος μοναδικότητας του επόμενου να βλέπει και αυτόν
        }
        if (!missing.isEmpty()) log.info("Δόθηκε κωδικός μέλους σε {} λογαριασμούς.", missing.size());
    }
}
