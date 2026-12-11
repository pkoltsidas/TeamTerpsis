package gr.team.app.web.admin;

import gr.team.app.dto.PlayerDtos.PlayerRequest;
import gr.team.app.dto.PlayerDtos.PlayerResponse;
import gr.team.app.service.ContentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/players")
public class AdminPlayerController {

    private final ContentService content;

    public AdminPlayerController(ContentService content) {
        this.content = content;
    }

    /** Όλοι οι παίκτες, και οι ανενεργοί. */
    @GetMapping
    public List<PlayerResponse> all() {
        return content.fullRoster();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerResponse create(@Valid @RequestBody PlayerRequest req) {
        return content.createPlayer(req);
    }

    @PutMapping("/{id}")
    public PlayerResponse update(@PathVariable String id, @Valid @RequestBody PlayerRequest req) {
        return content.updatePlayer(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        content.deletePlayer(id);
    }
}
