package com.teamboard.domain.project.permission;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.teamboard.domain.project.ProjectRole;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/**
 * [임시] 팀·프로젝트·권한 PR이 합쳐지면 그쪽 파일로 바뀝니다.
 * <p>
 * 그 전까지는 프로젝트 테이블이 없으므로 모든 접근을 거부합니다(404). 테스트는 이 빈을 목으로 바꿔 씁니다.
 */
@Component
public class ProjectAccess {

    /** 내 역할을 돌려주거나, 멤버가 아니면 404 PROJECT_NOT_FOUND, 역할이 모자라면 403 FORBIDDEN. */
    public ProjectRole require(Long projectId, Long userId, ProjectRole minRole) {
        ProjectRole role = findRole(projectId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.PROJECT_NOT_FOUND, "프로젝트를 찾을 수 없습니다."));
        if (!role.atLeast(minRole)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "권한이 없습니다.");
        }
        return role;
    }

    public Optional<ProjectRole> findRole(Long projectId, Long userId) {
        return Optional.empty();
    }
}
