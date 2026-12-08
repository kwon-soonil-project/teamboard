package com.teamboard.domain.schedule;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.domain.milestone.MilestoneRepository;
import com.teamboard.domain.milestone.MilestoneService;
import com.teamboard.domain.task.TaskService;
import com.teamboard.domain.task.dto.TaskSearchCondition;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;
import com.teamboard.global.security.CurrentUser;

import lombok.RequiredArgsConstructor;

/** GET /projects/{projectId}/calendar?from=&to= : 기간과 겹치는 작업 + 기간 안 마감 마일스톤. */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/calendar")
@RequiredArgsConstructor
public class CalendarController {

    /** 한 번에 볼 수 있는 최대 기간(일). 간트에서 1년 정도를 넉넉히 덮습니다. */
    static final long MAX_RANGE_DAYS = 400;

    private final TaskService taskService;
    private final MilestoneService milestoneService;
    private final MilestoneRepository milestoneRepository;

    @GetMapping
    @Transactional(readOnly = true)
    public CalendarResponse calendar(@PathVariable Long projectId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "조회 기간이 올바르지 않습니다. (최대 " + MAX_RANGE_DAYS + "일)",
                    Map.of("field", "to"));
        }
        Long userId = CurrentUser.id();
        var tasks = taskService.list(projectId, userId, new TaskSearchCondition(null, null, null, from, to));
        var milestones = milestoneService.withProgress(projectId,
                milestoneRepository.findInRange(projectId, from, to));
        return new CalendarResponse(from, to, tasks, milestones);
    }
}
