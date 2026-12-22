package gr.team.app.web.admin;

import gr.team.app.dto.RewardDtos.*;
import gr.team.app.service.RewardService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** Ο admin ορίζει πόντους και δώρα, παραδίδει ή απορρίπτει εξαργυρώσεις και διορθώνει πόντους. */
@RestController
@RequestMapping("/api/admin/rewards")
public class AdminRewardController {

    private final RewardService rewards;

    public AdminRewardController(RewardService rewards) {
        this.rewards = rewards;
    }

    @GetMapping
    public AdminRewards overview() {
        return rewards.overview();
    }

    /** Το νούμερο στην καρτέλα «Επιβραβεύσεις»: αιτήματα που περιμένουν. */
    @GetMapping("/pending-count")
    public PendingCount pendingCount() {
        return rewards.pendingCount();
    }

    @PutMapping("/rules")
    public AdminRewards rules(@Valid @RequestBody RulesRequest req) {
        return rewards.updateRules(req);
    }

    @PostMapping("/catalog")
    public AdminRewards create(@Valid @RequestBody RewardRequest req) {
        return rewards.createReward(req);
    }

    @PutMapping("/catalog/{id}")
    public AdminRewards update(@PathVariable String id, @Valid @RequestBody RewardRequest req) {
        return rewards.updateReward(id, req);
    }

    @DeleteMapping("/catalog/{id}")
    public AdminRewards delete(@PathVariable String id) {
        return rewards.deleteReward(id);
    }

    /** Το δώρο παραδόθηκε: αφαιρούνται οι πόντοι. */
    @PostMapping("/redemptions/{id}/complete")
    public AdminRewards complete(@PathVariable String id, @Valid @RequestBody(required = false) ResolveRequest req) {
        return rewards.complete(id, req == null ? null : req.note());
    }

    @PostMapping("/redemptions/{id}/reject")
    public AdminRewards reject(@PathVariable String id, @Valid @RequestBody(required = false) ResolveRequest req) {
        return rewards.reject(id, req == null ? null : req.note());
    }

    @PostMapping("/members/{userId}/adjust")
    public AdminRewards adjust(@PathVariable String userId, @Valid @RequestBody AdjustRequest req) {
        return rewards.adjust(userId, req.points(), req.note());
    }
}
