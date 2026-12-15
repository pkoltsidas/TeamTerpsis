package gr.team.app.service;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import gr.team.app.config.CacheConfig;
import gr.team.app.dto.StaffDtos.StaffRequest;
import gr.team.app.dto.StaffDtos.StaffResponse;
import gr.team.app.exception.NotFoundException;
import gr.team.app.model.StaffMember;
import gr.team.app.repository.StaffMemberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/** Τεχνικό επιτελείο: προπονητής → γυμναστής → ιατρός, και μέσα σε κάθε ρόλο αλφαβητικά. */
@Service
@Transactional(readOnly = true)
public class StaffService {

    private static final Comparator<StaffMember> ORDER = Comparator
            .comparing(StaffMember::getRole)
            .thenComparing(StaffMember::getLastName)
            .thenComparing(StaffMember::getFirstName);

    private final StaffMemberRepository staff;

    public StaffService(StaffMemberRepository staff) {
        this.staff = staff;
    }

    /** Για τους χρήστες: μόνο οι ενεργοί. */
    @Cacheable(CacheConfig.STAFF)
    public List<StaffResponse> active() {
        return staff.findByActiveTrue().stream().sorted(ORDER).map(StaffResponse::from).toList();
    }

    /** Για τον admin: και όσοι έφυγαν. */
    public List<StaffResponse> all() {
        return staff.findAll().stream().sorted(ORDER).map(StaffResponse::from).toList();
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.STAFF, allEntries = true)
    public StaffResponse create(StaffRequest req) {
        StaffMember s = new StaffMember(req.firstName().trim(), req.lastName().trim(), req.role());
        apply(s, req);
        return StaffResponse.from(staff.save(s));
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.STAFF, allEntries = true)
    public StaffResponse update(String id, StaffRequest req) {
        StaffMember s = find(id);
        s.setFirstName(req.firstName().trim());
        s.setLastName(req.lastName().trim());
        s.setRole(req.role());
        apply(s, req);
        return StaffResponse.from(s);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.STAFF, allEntries = true)
    public void delete(String id) {
        staff.delete(find(id));
    }

    private static void apply(StaffMember s, StaffRequest req) {
        s.setPhotoUrl(req.photoUrl() == null || req.photoUrl().isBlank() ? null : req.photoUrl().trim());
        if (req.active() != null) s.setActive(req.active());
    }

    private StaffMember find(String id) {
        return staff.findById(id).orElseThrow(() -> new NotFoundException("Το μέλος του επιτελείου " + id + " δεν βρέθηκε"));
    }
}
