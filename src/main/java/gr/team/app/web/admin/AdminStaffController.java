package gr.team.app.web.admin;

import gr.team.app.dto.StaffDtos.StaffRequest;
import gr.team.app.dto.StaffDtos.StaffResponse;
import gr.team.app.service.StaffService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Τεχνικό επιτελείο: προπονητής, γυμναστής, ιατρός. */
@RestController
@RequestMapping("/api/admin/staff")
public class AdminStaffController {

    private final StaffService staff;

    public AdminStaffController(StaffService staff) {
        this.staff = staff;
    }

    /** Όλοι, και οι ανενεργοί. */
    @GetMapping
    public List<StaffResponse> all() {
        return staff.all();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StaffResponse create(@Valid @RequestBody StaffRequest req) {
        return staff.create(req);
    }

    @PutMapping("/{id}")
    public StaffResponse update(@PathVariable String id, @Valid @RequestBody StaffRequest req) {
        return staff.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        staff.delete(id);
    }
}
