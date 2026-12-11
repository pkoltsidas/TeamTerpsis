package gr.team.app.web.admin;

import gr.team.app.dto.AuthDtos.UserResponse;
import gr.team.app.exception.NotFoundException;
import gr.team.app.model.AppUser;
import gr.team.app.repository.AppUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Ο admin βλέπει ποιοι έχουν μπει και μπορεί να αφαιρέσει κάποιον. */
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final AppUserRepository users;

    public AdminUserController(AppUserRepository users) {
        this.users = users;
    }

    @GetMapping
    public List<UserResponse> all() {
        return users.findAllByOrderByCreatedAtDesc().stream().map(UserResponse::from).toList();
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(@PathVariable String id) {
        AppUser u = users.findById(id).orElseThrow(() -> new NotFoundException("Ο χρήστης " + id + " δεν βρέθηκε"));
        if (u.isAdmin()) {
            throw new IllegalArgumentException("Ο admin δεν μπορεί να αφαιρεθεί από εδώ");
        }
        users.delete(u);
    }
}
