package com.teamboard.domain.document.revision;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentRevisionRepository extends JpaRepository<DocumentRevision, Long> {

    /** 목록용 요약 (본문·Yjs 상태 제외) */
    interface Summary {
        Long getId();

        int getRevisionNo();

        String getTitle();

        Long getEditorId();

        String getChangeNote();

        boolean isAutoSaved();

        LocalDateTime getCreatedAt();
    }

    List<Summary> findByDocumentIdOrderByRevisionNoDesc(Long documentId);

    Optional<DocumentRevision> findByDocumentIdAndRevisionNo(Long documentId, int revisionNo);

    Optional<DocumentRevision> findFirstByDocumentIdOrderByRevisionNoDesc(Long documentId);

    @Query("select coalesce(max(r.revisionNo), 0) from DocumentRevision r where r.documentId = :documentId")
    int findMaxRevisionNo(@Param("documentId") Long documentId);
}
