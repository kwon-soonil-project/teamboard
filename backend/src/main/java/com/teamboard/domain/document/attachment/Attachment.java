package com.teamboard.domain.document.attachment;

import com.teamboard.global.entity.BaseTimeEntity;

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

/** 첨부파일. 파일 자체는 S3 호환 스토리지(개발 MinIO, 운영 R2)에 두고 여기에는 정보만 저장합니다. */
@Entity
@Table(name = "attachments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Attachment extends BaseTimeEntity {

    public enum TargetType {
        DOCUMENT
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long projectId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TargetType targetType;

    @Column(nullable = false)
    private Long targetId;

    @Column(nullable = false)
    private String fileName;

    @Column(length = 150)
    private String contentType;

    @Column(nullable = false)
    private long size;

    @Column(nullable = false, length = 500)
    private String storageKey;

    @Column(nullable = false)
    private Long uploaderId;

    public Attachment(Long projectId, TargetType targetType, Long targetId, String fileName, String contentType,
            long size, String storageKey, Long uploaderId) {
        this.projectId = projectId;
        this.targetType = targetType;
        this.targetId = targetId;
        this.fileName = fileName;
        this.contentType = contentType;
        this.size = size;
        this.storageKey = storageKey;
        this.uploaderId = uploaderId;
    }
}
