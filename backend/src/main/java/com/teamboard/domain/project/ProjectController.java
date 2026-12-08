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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.domain.project.ProjectDtos.CreateProjectRequest;
import com.teamboard.domain.project.ProjectDtos.ManagerlessProject;
import com.teamboard.domain.project.ProjectDtos.ProjectMemberResponse;
import com.teamboard.domain.project.ProjectDtos.ProjectResponse;
import com.teamboard.domain.project.ProjectDtos.PutProjectMemberRequest;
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
    public List<ProjectResponse> list(@PathVariable Long teamId) {
        return projectService.listInTeam(teamId, CurrentUser.id());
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

    @DeleteMapping("/projects/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@perm.canManage(#projectId)")
    public void delete(@PathVariable Long projectId) {
        projectService.delete(projectId, CurrentUser.id());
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
