package com.teamboard.domain.document;

import java.time.LocalDateTime;

import com.teamboard.global.entity.BaseTimeEntity;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 프로젝트 문서. 본문은 Hocuspocus(Yjs)로 동시 편집하고, 여기에는 Yjs 원본과 Markdown 스냅샷을 저장합니다.
 * 하위 문서는 한 단계만 둡니다(parentId 가 있는 문서는 다시 부모가 될 수 없음).
 */
@Entity
@Table(name = "documents")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Document extends BaseTimeEntity {

    public static final int MAX_TITLE_LENGTH = 200;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long projectId;

    private Long parentId;

    @Column(nullable = false, length = MAX_TITLE_LENGTH)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DocumentCategory category;

    @Column(nullable = false)
    private int sortOrder;

    /** Markdown 스냅샷 */
    @Column(columnDefinition = "MEDIUMTEXT")
    private String content;

    /** Yjs 상태. 목록 조회 때 불러오지 않도록 지연 로딩합니다. */
    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column(columnDefinition = "LONGBLOB")
    private byte[] yjsState;

    @Column(nullable = false)
    private Long authorId;

    private Long lastEditorId;

    private LocalDateTime contentUpdatedAt;

    /** 제목·카테고리 동시 수정 충돌 확인용. 본문 저장(동시 편집)은 이 값을 올리지 않습니다. */
    @Version
    private Long version;

    private LocalDateTime deletedAt;

    public Document(Long projectId, Long parentId, String title, DocumentCategory category, int sortOrder,
            String content, Long authorId) {
        this.projectId = projectId;
        this.parentId = parentId;
        this.title = title;
        this.category = category;
        this.sortOrder = sortOrder;
        this.content = content;
        this.authorId = authorId;
        this.lastEditorId = authorId;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public boolean isChild() {
        return parentId != null;
    }

    public void rename(String title) {
        this.title = title;
    }

    public void changeCategory(DocumentCategory category) {
        this.category = category;
    }

    public void moveTo(Long parentId, int sortOrder) {
        this.parentId = parentId;
        this.sortOrder = sortOrder;
    }

    public void softDelete(LocalDateTime now) {
        this.deletedAt = now;
    }
}
