package com.teamboard.domain.team;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.teamboard.domain.team.TeamDtos.ChangeTeamRoleRequest;
import com.teamboard.domain.team.TeamDtos.CreateTeamRequest;
import com.teamboard.domain.team.TeamDtos.TeamMemberResponse;
import com.teamboard.domain.team.TeamDtos.TeamResponse;
import com.teamboard.domain.team.TeamDtos.UpdateTeamRequest;
import com.teamboard.global.security.CurrentUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/teams")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @GetMapping
    public List<TeamResponse> myTeams() {
        return teamService.myTeams(CurrentUser.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TeamResponse create(@Valid @RequestBody CreateTeamRequest request) {
        return teamService.create(CurrentUser.id(), request);
    }

    @GetMapping("/{teamId}")
    public TeamResponse get(@PathVariable Long teamId) {
        return teamService.get(teamId, CurrentUser.id());
    }

    @PatchMapping("/{teamId}")
    public TeamResponse update(@PathVariable Long teamId, @Valid @RequestBody UpdateTeamRequest request) {
        return teamService.update(teamId, CurrentUser.id(), request);
    }

    @DeleteMapping("/{teamId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long teamId) {
        teamService.delete(teamId, CurrentUser.id());
    }

    @GetMapping("/{teamId}/members")
    public List<TeamMemberResponse> members(@PathVariable Long teamId) {
        return teamService.members(teamId, CurrentUser.id());
    }

    @PatchMapping("/{teamId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeRole(@PathVariable Long teamId, @PathVariable Long userId,
            @Valid @RequestBody ChangeTeamRoleRequest request) {
        teamService.changeRole(teamId, CurrentUser.id(), userId, request.role());
    }

    /** 팀원 제거. 본인 id면 탈퇴입니다. */
    @DeleteMapping("/{teamId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable Long teamId, @PathVariable Long userId) {
        teamService.removeMember(teamId, CurrentUser.id(), userId);
    }
}
