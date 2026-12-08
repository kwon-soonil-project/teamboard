package com.teamboard.domain.project.permission;

import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.project.ProjectMemberRepository;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/**
 * 프로젝트 권한 확인의 단일 진입점.
 * <p>
 * 규칙은 하나입니다. project_members에 행이 있으면 그 역할, 없으면 접근 불가.
 * (팀에서 빠지면 그 팀 프로젝트의 멤버 행도 함께 지우므로 팀 소속은 따로 보지 않습니다.)
 * <ul>
 *   <li>멤버가 아니거나 프로젝트가 없으면 404 PROJECT_NOT_FOUND (존재를 숨김)</li>
 *   <li>멤버지만 역할이 모자라면 403 FORBIDDEN</li>
 * </ul>
 * REST 컨트롤러에서는 {@link ProjectPermissionEvaluator}("@perm")를, WebSocket·내부 API에서는 이 클래스를 직접 씁니다.
 */
@Component
@Transactional(readOnly = true)
public class ProjectAccess {

    private final ProjectMemberRepository projectMemberRepository;

    public ProjectAccess(ProjectMemberRepository projectMemberRepository) {
        this.projectMemberRepository = projectMemberRepository;
    }

    /** 사용자의 프로젝트 역할. 멤버가 아니면 비어 있습니다. */
    public Optional<ProjectRole> findRole(Long projectId, Long userId) {
        if (projectId == null || userId == null) {
            return Optional.empty();
        }
        return projectMemberRepository.findRole(projectId, userId);
    }

    /** minRole 이상이면 사용자의 역할을 돌려주고, 아니면 404/403 ApiException을 던집니다. */
    public ProjectRole require(Long projectId, Long userId, ProjectRole minRole) {
        ProjectRole role = findRole(projectId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.PROJECT_NOT_FOUND));
        if (!role.atLeast(minRole)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        return role;
    }

    /**
     * 작성자가 있는 자원(문서·작업·회의·댓글)의 삭제 권한.
     * MANAGER는 모두, EDITOR는 본인 작성분만 삭제할 수 있습니다.
     */
    public void requireDelete(Long projectId, Long userId, Long authorId) {
        ProjectRole role = require(projectId, userId, ProjectRole.EDITOR);
        if (role == ProjectRole.MANAGER || userId.equals(authorId)) {
            return;
        }
        throw new ApiException(ErrorCode.FORBIDDEN);
    }
}
