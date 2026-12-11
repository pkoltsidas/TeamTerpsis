package gr.team.app.web.admin;

import gr.team.app.dto.AnnouncementDtos.AnnouncementRequest;
import gr.team.app.dto.AnnouncementDtos.AnnouncementResponse;
import gr.team.app.service.AuthService;
import gr.team.app.service.ContentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/announcements")
public class AdminAnnouncementController {

    private final ContentService content;
    private final AuthService auth;

    public AdminAnnouncementController(ContentService content, AuthService auth) {
        this.content = content;
        this.auth = auth;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AnnouncementResponse create(@Valid @RequestBody AnnouncementRequest req, Authentication authentication) {
        return content.createAnnouncement(req, auth.currentUser(authentication.getName()));
    }

    @PutMapping("/{id}")
    public AnnouncementResponse update(@PathVariable String id, @Valid @RequestBody AnnouncementRequest req) {
        return content.updateAnnouncement(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        content.deleteAnnouncement(id);
    }
}
