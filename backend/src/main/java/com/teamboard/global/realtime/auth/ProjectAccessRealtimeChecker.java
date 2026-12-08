package com.teamboard.global.realtime.auth;

import org.springframework.stereotype.Component;

import com.teamboard.domain.project.permission.ProjectAccess;

/** 프로젝트 멤버(VIEWER 이상)면 프로젝트 토픽을 구독할 수 있습니다. */
@Component
class ProjectAccessRealtimeChecker implements RealtimeProjectAccessChecker {

    private final ProjectAccess projectAccess;

    ProjectAccessRealtimeChecker(ProjectAccess projectAccess) {
        this.projectAccess = projectAccess;
    }

    @Override
    public boolean canView(Long userId, Long projectId) {
        return projectAccess.findRole(projectId, userId).isPresent();
    }
}
