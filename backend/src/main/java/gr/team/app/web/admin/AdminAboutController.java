package gr.team.app.web.admin;

import gr.team.app.dto.AboutDtos.AboutRequest;
import gr.team.app.dto.AboutDtos.AboutResponse;
import gr.team.app.service.AboutService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** Ο admin αλλάζει τα κείμενα της σελίδας «Σύλλογος». */
@RestController
@RequestMapping("/api/admin/about")
public class AdminAboutController {

    private final AboutService about;

    public AdminAboutController(AboutService about) {
        this.about = about;
    }

    @PutMapping
    public AboutResponse update(@Valid @RequestBody AboutRequest req) {
        return about.update(req);
    }
}
