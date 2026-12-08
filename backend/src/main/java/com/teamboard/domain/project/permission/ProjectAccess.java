package com.teamboard.domain.project.permission;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.teamboard.domain.project.ProjectRole;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/**
 * [임시] 팀·프로젝트·권한 PR이 합쳐지면 그쪽 구현(project_members 기반)으로 대체됩니다.
 * 그 전까지는 아무 프로젝트에도 접근할 수 없습니다(모두 404).
 */
@Component
public class ProjectAccess {

    /** 내 역할이 required 이상이면 역할을 돌려주고, 멤버가 아니면 404, 역할이 모자라면 403 을 던집니다. */
    public ProjectRole require(Long projectId, Long userId, ProjectRole required) {
        ProjectRole role = findRole(projectId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.PROJECT_NOT_FOUND, "프로젝트를 찾을 수 없습니다."));
        if (!role.atLeast(required)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "권한이 없습니다.");
        }
        return role;
    }

    public Optional<ProjectRole> findRole(Long projectId, Long userId) {
        return Optional.empty();
    }
}
