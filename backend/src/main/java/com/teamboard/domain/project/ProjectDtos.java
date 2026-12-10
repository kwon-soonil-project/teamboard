package com.teamboard.domain.project;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.teamboard.domain.user.AccountType;

public final class ProjectDtos {

    private ProjectDtos() {
    }

    public record CreateProjectRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 2000) String description,
            LocalDate startDate,
            LocalDate endDate) {
    }

    /** 부분 수정. null인 필드는 바꾸지 않습니다. 기간을 지우려면 clearPeriod=true. */
    public record UpdateProjectRequest(
            @Size(min = 1, max = 100) String name,
            @Size(max = 2000) String description,
            ProjectStatus status,
            LocalDate startDate,
            LocalDate endDate,
            Boolean clearPeriod) {
    }

    /**
     * @param myRole     요청한 사용자의 유효 역할(보관된 프로젝트면 VIEWER). 프론트는 이 값으로 버튼을 숨기고, 최종 판단은 서버가 합니다.
     * @param memberRole 실제 멤버 역할. 보관된 프로젝트에서 MANAGER에게 "보관 해제" 버튼을 보여 줄 때 씁니다.
     * @param archived   보관(읽기 전용) 여부
     */
    public record ProjectResponse(Long id, Long teamId, String name, String description, ProjectStatus status,
            LocalDate startDate, LocalDate endDate, Long createdBy, LocalDateTime createdAt,
            LocalDateTime updatedAt, ProjectRole myRole, ProjectRole memberRole, boolean archived) {

        public static ProjectResponse of(Project p, ProjectRole memberRole) {
            ProjectRole effective = memberRole == null ? null : p.isArchived() ? ProjectRole.VIEWER : memberRole;
            return new ProjectResponse(p.getId(), p.getTeamId(), p.getName(), p.getDescription(), p.getStatus(),
                    p.getStartDate(), p.getEndDate(), p.getCreatedBy(), p.getCreatedAt(), p.getUpdatedAt(), effective,
                    memberRole, p.isArchived());
        }
    }

    /**
     * 휴지통의 프로젝트.
     * @param purgeAt 이 시각이 지나면 자동으로 영구 삭제됩니다.
     */
    public record TrashedProject(Long id, String name, LocalDateTime deletedAt, Long deletedBy,
            String deletedByName, LocalDateTime purgeAt) {
    }

    /** 영구 삭제 확인. 프로젝트 이름을 똑같이 다시 입력해야 합니다. */
    public record PurgeProjectRequest(@NotNull String confirmName) {
    }

    public record ProjectMemberResponse(Long userId, String name, String email, ProjectRole role,
            LocalDateTime addedAt, AccountType accountType) {
    }

    public record PutProjectMemberRequest(@NotNull ProjectRole role) {
    }

    /** MANAGER가 없는 프로젝트 (팀 OWNER가 새 MANAGER를 지정할 때 씀). */
    public record ManagerlessProject(Long id, String name) {
    }
}
