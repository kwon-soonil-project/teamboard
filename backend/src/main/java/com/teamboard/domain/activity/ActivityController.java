package com.teamboard.domain.activity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.global.security.CurrentUser;

/** 활동 기록 조회. 기록은 각 기능이 변경할 때 서버가 남기므로 쓰기 API 는 없습니다. */
@RestController
public class ActivityController {

    private final ActivityLogService service;

    public ActivityController(ActivityLogService service) {
        this.service = service;
    }

    /**
     * 프로젝트 활동, 최신순. 다음 페이지는 응답의 nextCursor 를 before 로 넘깁니다.
     * targetType+targetId 로 작업 하나·문서 하나의 기록만, actorId 로 한 사람의 기록만 볼 수 있습니다.
     */
    @GetMapping("/api/v1/projects/{projectId}/activities")
    public ActivityResponse.Page list(@PathVariable Long projectId,
            @RequestParam(required = false) Long before,
            @RequestParam(defaultValue = "30") int size,
            @RequestParam(required = false) ActivityTargetType targetType,
            @RequestParam(required = false) Long targetId,
            @RequestParam(required = false) Long actorId) {
        return service.list(projectId, CurrentUser.id(), before, size, targetType, targetId, actorId);
    }

    /** 내가 멤버인 모든 프로젝트의 활동, 최신순 (projectName 포함). */
    @GetMapping("/api/v1/activities")
    public ActivityResponse.Page mine(@RequestParam(required = false) Long before,
            @RequestParam(defaultValue = "20") int size) {
        return service.listForMember(CurrentUser.id(), before, size);
    }
}
