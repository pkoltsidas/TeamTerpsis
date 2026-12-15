package gr.team.app.service;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import gr.team.app.config.CacheConfig;
import gr.team.app.dto.AboutDtos.AboutFact;
import gr.team.app.dto.AboutDtos.AboutRequest;
import gr.team.app.dto.AboutDtos.AboutResponse;
import gr.team.app.dto.AboutDtos.HistoryEvent;
import gr.team.app.dto.AboutDtos.TeamContact;
import gr.team.app.dto.AboutDtos.TeamValue;
import gr.team.app.model.TeamProfile;
import gr.team.app.repository.TeamProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Η σελίδα «Σύλλογος». Μέχρι να την αλλάξει ο admin, επιστρέφει τα αρχικά κείμενα
 * (ίδια με το core/about-content.ts του frontend), χωρίς να γράφει τίποτα στη βάση.
 */
@Service
@Transactional(readOnly = true)
public class AboutService {

    private final TeamProfileRepository profiles;

    public AboutService(TeamProfileRepository profiles) {
        this.profiles = profiles;
    }

    @Cacheable(CacheConfig.ABOUT)
    public AboutResponse get() {
        return profiles.findById(TeamProfile.SINGLETON_ID)
                .map(AboutService::toResponse)
                .orElseGet(AboutService::defaults);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.ABOUT, allEntries = true)
    public AboutResponse update(AboutRequest req) {
        TeamProfile p = profiles.findById(TeamProfile.SINGLETON_ID).orElseGet(TeamProfile::new);
        p.replace(
                req.facts().stream().map(f -> new AboutFact(f.label().trim(), f.value().trim())).toList(),
                req.intro().stream().map(String::trim).toList(),
                req.history().stream().map(h -> new HistoryEvent(h.year().trim(), h.title().trim(), trim(h.text()))).toList(),
                req.values().stream().map(v -> new TeamValue(v.title().trim(), trim(v.text()))).toList(),
                req.contact() == null ? TeamContact.empty() : req.contact().cleaned());
        return toResponse(profiles.save(p));
    }

    private static AboutResponse toResponse(TeamProfile p) {
        // Αντίγραφα: η απάντηση μένει στο cache και δεν πρέπει να μοιράζεται λίστες με το entity
        return new AboutResponse(List.copyOf(p.getFacts()), List.copyOf(p.getIntro()), List.copyOf(p.getHistory()),
                List.copyOf(p.getValues()), p.getContact(), p.getUpdatedAt());
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    /** Τα κείμενα που είχε το frontend πριν γίνει η σελίδα επεξεργάσιμη. */
    private static AboutResponse defaults() {
        return new AboutResponse(
                List.of(
                        new AboutFact("Ίδρυση", "1958"),
                        new AboutFact("Έδρα", "Τερψιθέα, Γλυφάδα"),
                        new AboutFact("Χρώματα", "Μπλε – Λευκό"),
                        new AboutFact("Γήπεδο", "[Συμπλήρωσε το γήπεδο]")),
                List.of(
                        "Ο Αθλητικός Όμιλος Τερψιθέας Γλυφάδας ιδρύθηκε το 1958 και από τότε είναι κομμάτι της γειτονιάς. Γενιές παιδιών της Τερψιθέας έμαθαν μπάλα στα γηπεδάκια της περιοχής και φόρεσαν τη μπλε-λευκή φανέλα.",
                        "Για εμάς η ομάδα δεν είναι μόνο τα αποτελέσματα της Κυριακής. Είναι οι φίλοι που μαζεύονται στην κερκίδα, οι προπονήσεις μετά τη δουλειά και το σχολείο, και η περηφάνια να εκπροσωπείς τον τόπο σου.",
                        "[Συμπλήρωσε: σε ποια κατηγορία / ένωση αγωνίζεται σήμερα η ομάδα, τμήματα υποδομής κ.λπ.]"),
                List.of(
                        new HistoryEvent("1958", "Η ίδρυση", "Κάτοικοι της Τερψιθέας ιδρύουν τον Α.Ο. Τερψιθέας Γλυφάδας, με χρώματα το μπλε και το λευκό."),
                        new HistoryEvent("[Έτος]", "[Συμπλήρωσε: π.χ. πρώτη άνοδος κατηγορίας]", "[Μια-δυο προτάσεις για το γεγονός.]"),
                        new HistoryEvent("[Έτος]", "[Συμπλήρωσε: π.χ. κατάκτηση κυπέλλου ή πρωταθλήματος]", "[Μια-δυο προτάσεις για το γεγονός.]"),
                        new HistoryEvent("Σήμερα", "Η ομάδα συνεχίζει", "Με παίκτες από τη γειτονιά και τον κόσμο της Τερψιθέας δίπλα της, η ομάδα συνεχίζει να γράφει την ιστορία της.")),
                List.of(
                        new TeamValue("Γειτονιά", "Η ομάδα ανήκει στην Τερψιθέα και στους ανθρώπους της."),
                        new TeamValue("Ομαδικότητα", "Κερδίζουμε μαζί, χάνουμε μαζί, προπονούμαστε μαζί."),
                        new TeamValue("Ήθος", "Σεβασμός σε αντιπάλους, διαιτητές και φιλάθλους, μέσα και έξω από το γήπεδο.")),
                new TeamContact("", "", "", "", "Τερψιθέα, Γλυφάδα", "", ""),
                null);
    }
}
