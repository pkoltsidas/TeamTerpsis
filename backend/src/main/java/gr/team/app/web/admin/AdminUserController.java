package gr.team.app.web.admin;

import gr.team.app.dto.AuthDtos.UserResponse;
import gr.team.app.repository.AppUserRepository;
import gr.team.app.service.AccountService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Ο admin βλέπει ποιοι έχουν μπει και μπορεί να αφαιρέσει κάποιον. */
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final AppUserRepository users;
    private final AccountService accounts;

    public AdminUserController(AppUserRepository users, AccountService accounts) {
        this.users = users;
        this.accounts = accounts;
    }

    @GetMapping
    public List<UserResponse> all() {
        return users.findAllByOrderByCreatedAtDesc().stream().map(UserResponse::from).toList();
    }

    /** Σβήνει και τη φωτογραφία του (παλιότερα έμενε ορφανή στη βάση). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        accounts.deleteByAdmin(id);
    }
}
