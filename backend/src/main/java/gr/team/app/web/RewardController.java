package gr.team.app.web;

import gr.team.app.dto.RewardDtos.FavoriteRequest;
import gr.team.app.dto.RewardDtos.MyRewards;
import gr.team.app.dto.RewardDtos.RedeemRequest;
import gr.team.app.dto.RewardDtos.RewardSummary;
import gr.team.app.service.RewardService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Οι επιβραβεύσεις μου: πόντοι, αγαπημένος παίκτης, κατάλογος δώρων, αιτήματα εξαργύρωσης. */
@RestController
@RequestMapping("/api/me/rewards")
public class RewardController {

    private final RewardService rewards;

    public RewardController(RewardService rewards) {
        this.rewards = rewards;
    }

    @GetMapping
    public MyRewards mine(Authentication auth) {
        return rewards.mine(auth.getName());
    }

    /** Πόντοι και δώρα που μπορώ να πάρω: για το μενού (πόντοι) και την ειδοποίηση «Ένα δώρο περιμένει». */
    @GetMapping("/summary")
    public RewardSummary summary(Authentication auth) {
        return rewards.summary(auth.getName());
    }

    @PutMapping("/favorite")
    public MyRewards favorite(Authentication auth, @Valid @RequestBody FavoriteRequest req) {
        return rewards.setFavorite(auth.getName(), req.playerId());
    }

    @PostMapping("/redeem")
    public MyRewards redeem(Authentication auth, @Valid @RequestBody RedeemRequest req) {
        return rewards.redeem(auth.getName(), req.rewardId());
    }

    @PostMapping("/redemptions/{id}/cancel")
    public MyRewards cancel(Authentication auth, @PathVariable String id) {
        return rewards.cancel(auth.getName(), id);
    }
}
