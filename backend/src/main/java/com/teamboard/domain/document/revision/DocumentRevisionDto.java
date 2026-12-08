package com.teamboard.domain.document.revision;

import java.time.LocalDateTime;

import jakarta.validation.constraints.Size;

public final class DocumentRevisionDto {

    private DocumentRevisionDto() {
    }

    public record Summary(
            int revisionNo,
            String title,
            Long editorId,
            String changeNote,
            boolean autoSaved,
            LocalDateTime createdAt) {

        static Summary of(DocumentRevisionRepository.Summary s) {
            return new Summary(s.getRevisionNo(), s.getTitle(), s.getEditorId(), s.getChangeNote(), s.isAutoSaved(),
                    s.getCreatedAt());
        }

        static Summary of(DocumentRevision r) {
            return new Summary(r.getRevisionNo(), r.getTitle(), r.getEditorId(), r.getChangeNote(), r.isAutoSaved(),
                    r.getCreatedAt());
        }
    }

    public record Detail(
            int revisionNo,
            String title,
            String content,
            Long editorId,
            String changeNote,
            boolean autoSaved,
            LocalDateTime createdAt) {

        static Detail of(DocumentRevision r) {
            return new Detail(r.getRevisionNo(), r.getTitle(), r.getContent(), r.getEditorId(), r.getChangeNote(),
                    r.isAutoSaved(), r.getCreatedAt());
        }
    }

    public record CreateRequest(@Size(max = 200) String changeNote) {
    }
}
