package com.teamboard.domain.project;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.domain.project.ProjectDtos.CreateProjectRequest;
import com.teamboard.domain.project.ProjectDtos.ManagerlessProject;
import com.teamboard.domain.project.ProjectDtos.ProjectMemberResponse;
import com.teamboard.domain.project.ProjectDtos.ProjectResponse;
import com.teamboard.domain.project.ProjectDtos.PurgeProjectRequest;
import com.teamboard.domain.project.ProjectDtos.PutProjectMemberRequest;
import com.teamboard.domain.project.ProjectDtos.TrashedProject;
import com.teamboard.domain.project.ProjectDtos.UpdateProjectRequest;
import com.teamboard.global.security.CurrentUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1")
public class ProjectController {

    private final ProjectService projectService;
    private final ProjectMemberService projectMemberService;

    public ProjectController(ProjectService projectService, ProjectMemberService projectMemberService) {
        this.projectService = projectService;
        this.projectMemberService = projectMemberService;
    }

    @GetMapping("/teams/{teamId}/projects")
    @PreAuthorize("@perm.isTeamMember(#teamId)")
    public List<ProjectResponse> list(@PathVariable Long teamId,
            @RequestParam(defaultValue = "false") boolean archived) {
        return projectService.listInTeam(teamId, CurrentUser.id(), archived);
    }

    @PostMapping("/teams/{teamId}/projects")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreateProject(#teamId)")
    public ProjectResponse create(@PathVariable Long teamId, @Valid @RequestBody CreateProjectRequest request) {
        return projectService.create(teamId, CurrentUser.id(), request);
    }

    @GetMapping("/teams/{teamId}/managerless-projects")
    @PreAuthorize("@perm.isTeamOwner(#teamId)")
    public List<ManagerlessProject> managerless(@PathVariable Long teamId) {
        return projectService.managerless(teamId, CurrentUser.id());
    }

    @GetMapping("/projects/{projectId}")
    @PreAuthorize("@perm.canView(#projectId)")
    public ProjectResponse get(@PathVariable Long projectId) {
        return projectService.get(projectId, CurrentUser.id());
    }

    @PatchMapping("/projects/{projectId}")
    @PreAuthorize("@perm.canManage(#projectId)")
    public ProjectResponse update(@PathVariable Long projectId, @Valid @RequestBody UpdateProjectRequest request) {
        return projectService.update(projectId, CurrentUser.id(), request);
    }

    /** 휴지통으로 보내기 (MANAGER). 30일 안에 복구할 수 있습니다. 보관된 프로젝트도 보낼 수 있어 서비스에서 확인합니다. */
    @DeleteMapping("/projects/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long projectId) {
        projectService.delete(projectId, CurrentUser.id());
    }

    /** 보관 (MANAGER): 읽기 전용, 팀 홈 기본 목록에서 숨김. */
    @PostMapping("/projects/{projectId}/archive")
    public ProjectResponse archive(@PathVariable Long projectId) {
        return projectService.archive(projectId, CurrentUser.id());
    }

    @PostMapping("/projects/{projectId}/unarchive")
    public ProjectResponse unarchive(@PathVariable Long projectId) {
        return projectService.unarchive(projectId, CurrentUser.id());
    }

    /** 팀 휴지통 (팀 OWNER는 전부, 그 밖에는 내가 MANAGER인 프로젝트). */
    @GetMapping("/teams/{teamId}/trash")
    public List<TrashedProject> trash(@PathVariable Long teamId) {
        return projectService.trash(teamId, CurrentUser.id());
    }

    @PostMapping("/projects/{projectId}/restore")
    public ProjectResponse restore(@PathVariable Long projectId) {
        return projectService.restore(projectId, CurrentUser.id());
    }

    /** 영구 삭제. 휴지통에 있어야 하고 confirmName에 프로젝트 이름을 똑같이 넣어야 합니다. */
    @PostMapping("/projects/{projectId}/purge")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void purge(@PathVariable Long projectId, @Valid @RequestBody PurgeProjectRequest request) {
        projectService.purge(projectId, CurrentUser.id(), request.confirmName());
    }

    @GetMapping("/projects/{projectId}/members")
    @PreAuthorize("@perm.canView(#projectId)")
    public List<ProjectMemberResponse> members(@PathVariable Long projectId) {
        return projectMemberService.members(projectId, CurrentUser.id());
    }

    /** 팀원을 프로젝트에 넣거나 역할 변경. 권한 규칙이 특수해서(팀 OWNER 예외) 서비스에서 확인합니다. */
    @PutMapping("/projects/{projectId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void putMember(@PathVariable Long projectId, @PathVariable Long userId,
            @Valid @RequestBody PutProjectMemberRequest request) {
        projectMemberService.put(projectId, CurrentUser.id(), userId, request.role());
    }

    /** 프로젝트에서 제외 (MANAGER), 본인이면 나가기. */
    @DeleteMapping("/projects/{projectId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable Long projectId, @PathVariable Long userId) {
        projectMemberService.remove(projectId, CurrentUser.id(), userId);
    }
}
