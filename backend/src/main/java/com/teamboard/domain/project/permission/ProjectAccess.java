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
 * project_members에 행이 있으면 그 역할, 없으면 접근 불가.
 * (팀에서 빠지면 그 팀 프로젝트의 멤버 행도 함께 지우므로 팀 소속은 따로 보지 않습니다.)
 * <ul>
 *   <li>멤버가 아니거나, 프로젝트가 없거나, 휴지통에 있으면 404 PROJECT_NOT_FOUND (존재를 숨김)</li>
 *   <li>멤버지만 역할이 모자라면 403 FORBIDDEN</li>
 *   <li>보관된 프로젝트는 읽기 전용: 유효 역할이 VIEWER로 낮아지고, 쓰기는 403 PROJECT_ARCHIVED</li>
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

    /** 사용자의 유효 역할(보관된 프로젝트면 VIEWER). 멤버가 아니거나 휴지통이면 비어 있습니다. */
    public Optional<ProjectRole> findRole(Long projectId, Long userId) {
        return findMembership(projectId, userId).map(Membership::effectiveRole);
    }

    /** minRole 이상이면 사용자의 유효 역할을 돌려주고, 아니면 404/403 ApiException을 던집니다. */
    public ProjectRole require(Long projectId, Long userId, ProjectRole minRole) {
        Membership m = findMembership(projectId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.PROJECT_NOT_FOUND));
        ProjectRole role = m.effectiveRole();
        if (!role.atLeast(minRole)) {
            throw new ApiException(m.archived() && m.role().atLeast(minRole)
                    ? ErrorCode.PROJECT_ARCHIVED : ErrorCode.FORBIDDEN);
        }
        return role;
    }

    /**
     * VIEWER도 할 수 있는 쓰기(댓글, 회의 참석 응답 등). 보관된 프로젝트에서는 막습니다.
     */
    public ProjectRole requireParticipate(Long projectId, Long userId) {
        Membership m = findMembership(projectId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.PROJECT_NOT_FOUND));
        if (m.archived()) {
            throw new ApiException(ErrorCode.PROJECT_ARCHIVED);
        }
        return m.role();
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

    /**
     * 보관된 프로젝트도 포함한 실제 MANAGER 확인. 보관·보관 해제·휴지통으로 보내기에만 씁니다.
     */
    public void requireManagerEvenIfArchived(Long projectId, Long userId) {
        Membership m = findMembership(projectId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.PROJECT_NOT_FOUND));
        if (m.role() != ProjectRole.MANAGER) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    /** 멤버 역할과 실제 역할(보관 무시). 휴지통이면 비어 있습니다. */
    public Optional<Membership> findMembership(Long projectId, Long userId) {
        if (projectId == null || userId == null) {
            return Optional.empty();
        }
        return projectMemberRepository.findMembership(projectId, userId).filter(m -> !m.trashed());
    }
}
