package com.teamboard.domain.project;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    /** 팀의 프로젝트 중 사용자가 멤버인 것만. */
    @Query("""
            select p from Project p
            where p.teamId = :teamId
              and p.id in (select m.projectId from ProjectMember m where m.userId = :userId)
            order by p.createdAt desc
            """)
    List<Project> findAllInTeamForMember(Long teamId, Long userId);

    List<Project> findAllByTeamId(Long teamId);
}
