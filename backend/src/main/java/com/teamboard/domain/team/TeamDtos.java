package com.teamboard.domain.team;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.teamboard.domain.user.AccountType;

public final class TeamDtos {

    private TeamDtos() {
    }

    public record CreateTeamRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 500) String description) {
    }

    public record UpdateTeamRequest(
            @Size(min = 1, max = 100) String name,
            @Size(max = 500) String description) {
    }

    public record TeamResponse(Long id, String name, String description, Long ownerId, TeamRole myRole,
            LocalDateTime createdAt) {

        public static TeamResponse of(Team team, TeamRole myRole) {
            return new TeamResponse(team.getId(), team.getName(), team.getDescription(), team.getOwnerId(), myRole,
                    team.getCreatedAt());
        }
    }

    public record ChangeTeamRoleRequest(@NotNull TeamRole role) {
    }

    public record TeamMemberResponse(Long userId, String name, String email, TeamRole role, LocalDateTime joinedAt,
            AccountType accountType) {
    }
}
