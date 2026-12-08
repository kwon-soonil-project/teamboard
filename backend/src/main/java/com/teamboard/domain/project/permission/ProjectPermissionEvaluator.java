package com.teamboard.domain.project.permission;

import org.springframework.stereotype.Component;

import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.team.TeamAccess;
import com.teamboard.domain.team.TeamRole;
import com.teamboard.global.security.CurrentUser;

/**
 * 메서드 보안 SpEL에서 쓰는 권한 확인 빈. 현재 로그인 사용자 기준으로 검사합니다.
 *
 * <pre>
 * &#64;PreAuthorize("&#64;perm.canView(#projectId)")    // VIEWER 이상
 * &#64;PreAuthorize("&#64;perm.canEdit(#projectId)")    // EDITOR 이상
 * &#64;PreAuthorize("&#64;perm.canManage(#projectId)")  // MANAGER
 * &#64;PreAuthorize("&#64;perm.canCreateProject(#teamId)")
 * </pre>
 *
 * 각 메서드는 허용이면 true를 돌려주고, 거부면 ApiException(404 또는 403)을 던져
 * 응답 코드가 ProjectAccess를 직접 쓸 때와 같게 맞춥니다.
 * 작성자 확인이 필요한 삭제는 자원을 읽은 뒤 서비스에서 {@link ProjectAccess#requireDelete}를 부르세요.
 */
@Component("perm")
public class ProjectPermissionEvaluator {

    private final ProjectAccess projectAccess;
    private final TeamAccess teamAccess;

    public ProjectPermissionEvaluator(ProjectAccess projectAccess, TeamAccess teamAccess) {
        this.projectAccess = projectAccess;
        this.teamAccess = teamAccess;
    }

    public boolean canView(Long projectId) {
        projectAccess.require(projectId, CurrentUser.id(), ProjectRole.VIEWER);
        return true;
    }

    public boolean canEdit(Long projectId) {
        projectAccess.require(projectId, CurrentUser.id(), ProjectRole.EDITOR);
        return true;
    }

    public boolean canManage(Long projectId) {
        projectAccess.require(projectId, CurrentUser.id(), ProjectRole.MANAGER);
        return true;
    }

    /** MANAGER이거나, 본인이 작성한 자원인 EDITOR. */
    public boolean canDelete(Long projectId, Long authorId) {
        projectAccess.requireDelete(projectId, CurrentUser.id(), authorId);
        return true;
    }

    /** 프로젝트 생성은 팀 OWNER·ADMIN만. */
    public boolean canCreateProject(Long teamId) {
        return isTeamAdmin(teamId);
    }

    public boolean isTeamMember(Long teamId) {
        teamAccess.require(teamId, CurrentUser.id(), TeamRole.MEMBER);
        return true;
    }

    public boolean isTeamAdmin(Long teamId) {
        teamAccess.require(teamId, CurrentUser.id(), TeamRole.ADMIN);
        return true;
    }

    public boolean isTeamOwner(Long teamId) {
        teamAccess.require(teamId, CurrentUser.id(), TeamRole.OWNER);
        return true;
    }
}
