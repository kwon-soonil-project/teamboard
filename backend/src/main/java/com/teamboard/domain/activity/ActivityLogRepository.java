package com.teamboard.domain.activity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {

    /** 최신순. before/targetType/targetId/actorId 가 null 이면 그 조건은 빼고 찾습니다. */
    @Query("""
            select a from ActivityLog a
            where a.projectId = :projectId
              and (:before is null or a.id < :before)
              and (:targetType is null or a.targetType = :targetType)
              and (:targetId is null or a.targetId = :targetId)
              and (:actorId is null or a.actorId = :actorId)
            order by a.id desc
            """)
    List<ActivityLog> findPage(@Param("projectId") Long projectId, @Param("before") Long before,
            @Param("targetType") ActivityTargetType targetType, @Param("targetId") Long targetId,
            @Param("actorId") Long actorId, Pageable pageable);

    /** 내가 멤버인 모든 프로젝트의 활동, 최신순. */
    @Query("""
            select a from ActivityLog a
            where a.projectId in (select m.projectId from ProjectMember m where m.userId = :userId)
              and (:before is null or a.id < :before)
            order by a.id desc
            """)
    List<ActivityLog> findPageForMember(@Param("userId") Long userId, @Param("before") Long before,
            Pageable pageable);

    Optional<ActivityLog> findFirstByProjectIdAndActorIdAndActionAndTargetIdAndOccurredAtAfterOrderByIdDesc(
            Long projectId, Long actorId, ActivityAction action, Long targetId, LocalDateTime after);
}
