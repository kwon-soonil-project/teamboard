package com.teamboard.domain.document.template;

import com.teamboard.global.entity.BaseTimeEntity;

import com.teamboard.domain.document.DocumentCategory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 문서 템플릿. projectId 가 null 이면 모든 프로젝트에서 쓰는 기본 템플릿입니다. 본문은 Markdown. */
@Entity
@Table(name = "document_templates")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DocumentTemplate extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long projectId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 300)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DocumentCategory category;

    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String content;

    private Long createdBy;

    public DocumentTemplate(Long projectId, String name, String description, DocumentCategory category,
            String content, Long createdBy) {
        this.projectId = projectId;
        this.name = name;
        this.description = description;
        this.category = category;
        this.content = content;
        this.createdBy = createdBy;
    }

    public boolean isBuiltIn() {
        return projectId == null;
    }
}
