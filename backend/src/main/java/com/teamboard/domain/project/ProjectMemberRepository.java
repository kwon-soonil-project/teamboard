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

    List<ProjectMember> findAllByProjectIdOrderById(Long projectId);

    List<ProjectMember> findAllByUserIdAndProjectIdIn(Long userId, Collection<Long> projectIds);

    long countByProjectIdAndRole(Long projectId, ProjectRole role);
}
