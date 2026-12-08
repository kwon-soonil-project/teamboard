package com.teamboard.domain.document;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface DocumentRepository extends JpaRepository<Document, Long> {

    Optional<Document> findByIdAndProjectIdAndDeletedAtIsNull(Long id, Long projectId);

    Optional<Document> findByIdAndDeletedAtIsNull(Long id);

    /** 목록용 (본문·Yjs 상태는 읽지 않음) */
    @Query("select new com.teamboard.domain.document.DocumentDto$Summary("
            + "d.id, d.parentId, d.title, d.category, d.sortOrder, d.authorId, d.lastEditorId, "
            + "d.createdAt, d.updatedAt, d.contentUpdatedAt) "
            + "from Document d where d.projectId = :projectId and d.deletedAt is null "
            + "and (:category is null or d.category = :category) "
            + "and (:q is null or lower(d.title) like lower(concat('%', :q, '%')) "
            + "     or lower(d.content) like lower(concat('%', :q, '%'))) "
            + "order by d.sortOrder asc, d.id asc")
    List<DocumentDto.Summary> findSummaries(@Param("projectId") Long projectId,
            @Param("category") DocumentCategory category, @Param("q") String q);

    List<Document> findByParentIdAndDeletedAtIsNull(Long parentId);

    boolean existsByParentIdAndDeletedAtIsNull(Long parentId);

    @Query("select coalesce(max(d.sortOrder), -1) from Document d "
            + "where d.projectId = :projectId and d.deletedAt is null "
            + "and ((:parentId is null and d.parentId is null) or d.parentId = :parentId)")
    int findMaxSortOrder(@Param("projectId") Long projectId, @Param("parentId") Long parentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Document d where d.id = :id")
    Optional<Document> findByIdForUpdate(@Param("id") Long id);

    /**
     * 동시 편집 서버가 보낸 본문을 저장합니다. 제목용 version 은 건드리지 않도록 직접 UPDATE 합니다.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Document d set d.yjsState = :state, d.content = :content, "
            + "d.lastEditorId = coalesce(:editorId, d.lastEditorId), d.contentUpdatedAt = :now, d.updatedAt = :now "
            + "where d.id = :id")
    int updateContent(@Param("id") Long id, @Param("state") byte[] state, @Param("content") String content,
            @Param("editorId") Long editorId, @Param("now") LocalDateTime now);
}
