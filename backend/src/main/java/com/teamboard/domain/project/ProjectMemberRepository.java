package com.teamboard.domain.project;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, Long> {

    Optional<ProjectMember> findByProjectIdAndUserId(Long projectId, Long userId);

    @Query("select m.role from ProjectMember m where m.projectId = :projectId and m.userId = :userId")
    Optional<ProjectRole> findRole(Long projectId, Long userId);

    /** 멤버 역할과 프로젝트 상태를 한 번에 읽습니다 (권한 확인용). */
    @Query("""
            select new com.teamboard.domain.project.permission.Membership(m.role, p.status, p.deletedAt)
            from ProjectMember m, Project p
            where p.id = m.projectId and m.projectId = :projectId and m.userId = :userId
            """)
    Optional<com.teamboard.domain.project.permission.Membership> findMembership(Long projectId, Long userId);

    List<ProjectMember> findAllByProjectIdOrderById(Long projectId);

    List<ProjectMember> findAllByUserIdAndProjectIdIn(Long userId, Collection<Long> projectIds);

    long countByProjectIdAndRole(Long projectId, ProjectRole role);
}
