package com.teamboard.domain.document.revision;

import com.teamboard.global.entity.BaseTimeEntity;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 문서 버전. 10분마다 자동으로, 또는 "버전 저장"·복원 때 남깁니다. */
@Entity
@Table(name = "document_revisions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DocumentRevision extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long documentId;

    @Column(nullable = false)
    private int revisionNo;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "MEDIUMTEXT")
    private String content;

    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column(columnDefinition = "LONGBLOB")
    private byte[] yjsState;

    private Long editorId;

    @Column(length = 200)
    private String changeNote;

    @Column(nullable = false)
    private boolean autoSaved;

    public DocumentRevision(Long documentId, int revisionNo, String title, String content, byte[] yjsState,
            Long editorId, String changeNote, boolean autoSaved) {
        this.documentId = documentId;
        this.revisionNo = revisionNo;
        this.title = title;
        this.content = content;
        this.yjsState = yjsState;
        this.editorId = editorId;
        this.changeNote = changeNote;
        this.autoSaved = autoSaved;
    }
}
