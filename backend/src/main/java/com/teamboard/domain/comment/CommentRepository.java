package com.teamboard.domain.comment;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    @EntityGraph(attributePaths = "mentionIds")
    List<Comment> findByProjectIdAndTargetTypeAndTargetIdOrderByIdAsc(Long projectId, CommentTargetType targetType,
            Long targetId);

    Optional<Comment> findByIdAndProjectId(Long id, Long projectId);

    boolean existsByParentIdAndDeletedAtIsNull(Long parentId);

    /** 대상별 (삭제되지 않은) 댓글 수. [targetId, count] */
    @Query("""
            select c.targetId, count(c) from Comment c
            where c.projectId = :projectId and c.targetType = :targetType and c.deletedAt is null
            group by c.targetId
            """)
    List<Object[]> countByTarget(@Param("projectId") Long projectId, @Param("targetType") CommentTargetType targetType);
}
