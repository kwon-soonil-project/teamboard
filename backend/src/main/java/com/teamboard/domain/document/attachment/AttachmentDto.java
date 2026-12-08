package com.teamboard.domain.document.attachment;

import java.time.LocalDateTime;

public record AttachmentDto(
        Long id,
        Long documentId,
        String fileName,
        String contentType,
        long size,
        Long uploaderId,
        LocalDateTime createdAt,
        String downloadUrl) {

    static AttachmentDto of(Attachment a) {
        return new AttachmentDto(a.getId(), a.getTargetId(), a.getFileName(), a.getContentType(), a.getSize(),
                a.getUploaderId(), a.getCreatedAt(),
                "/api/v1/projects/" + a.getProjectId() + "/attachments/" + a.getId() + "/download");
    }
}
