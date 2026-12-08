package com.teamboard.domain.dashboard;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.global.security.CurrentUser;

@RestController
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /**
     * 프로젝트 개요 화면 집계.
     *
     * @param date 브라우저의 오늘 날짜(YYYY-MM-DD). 이번 주·지연 판단 기준이며, 없으면 서버 날짜.
     */
    @GetMapping("/api/v1/projects/{projectId}/dashboard")
    public DashboardResponse get(@PathVariable Long projectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return dashboardService.get(projectId, CurrentUser.id(), date);
    }
}
