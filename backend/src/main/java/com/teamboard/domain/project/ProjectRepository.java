package com.teamboard.domain.project;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    /** 팀의 프로젝트 중 사용자가 멤버인 것만 (휴지통 제외). */
    @Query("""
            select p from Project p
            where p.teamId = :teamId and p.deletedAt is null
              and p.id in (select m.projectId from ProjectMember m where m.userId = :userId)
            order by p.createdAt desc
            """)
    List<Project> findAllInTeamForMember(Long teamId, Long userId);

    /** 팀의 모든 프로젝트 (휴지통 포함). */
    List<Project> findAllByTeamId(Long teamId);

    List<Project> findAllByTeamIdAndDeletedAtIsNull(Long teamId);

    /** 팀의 휴지통. */
    List<Project> findAllByTeamIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(Long teamId);

    /** 보관 기간이 지나 영구 삭제할 프로젝트. */
    List<Project> findAllByDeletedAtBefore(LocalDateTime cutoff);
}
