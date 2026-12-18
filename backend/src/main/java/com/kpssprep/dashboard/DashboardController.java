package com.kpssprep.dashboard;

import com.kpssprep.dashboard.DashboardDtos.DashboardResponse;
import com.kpssprep.dashboard.DashboardDtos.WeekPoint;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final DashboardService dashboard;
    private final StudyStatsService stats;

    public DashboardController(DashboardService dashboard, StudyStatsService stats) {
        this.dashboard = dashboard;
        this.stats = stats;
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard() {
        return dashboard.build();
    }

    @GetMapping("/stats/weekly")
    public List<WeekPoint> weekly(@RequestParam(defaultValue = "8") int weeks) {
        return stats.weeklyTrend(Math.max(1, Math.min(weeks, 52)));
    }
}
