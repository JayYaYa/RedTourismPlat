package com.jayyaya.redstoryplatform.module.archive.controller;

import com.jayyaya.redstoryplatform.common.Result;
import com.jayyaya.redstoryplatform.module.archive.service.LeaderboardService;
import com.jayyaya.redstoryplatform.module.archive.vo.LeaderboardVO;
import com.jayyaya.redstoryplatform.security.ActorContext;
import com.jayyaya.redstoryplatform.security.GuestTokenResolver;
import com.jayyaya.redstoryplatform.security.RateLimit;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 星火排行榜控制器。
 */
@RestController
@RequestMapping("/api/leaderboard")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;
    private final GuestTokenResolver guestTokenResolver;

    public LeaderboardController(LeaderboardService leaderboardService,
                                 GuestTokenResolver guestTokenResolver) {
        this.leaderboardService = leaderboardService;
        this.guestTokenResolver = guestTokenResolver;
    }

    @RateLimit(key = "archive_leaderboard", windowSeconds = 60, maxRequests = 60)
    @GetMapping
    public Result<LeaderboardVO> getLeaderboard(
            @RequestParam(defaultValue = "week") String period,
            @RequestParam(defaultValue = "50") Integer limit) {
        ActorContext actor = guestTokenResolver.requireRegisteredUser();
        return Result.ok(leaderboardService.getLeaderboard(actor, period, limit));
    }
}
