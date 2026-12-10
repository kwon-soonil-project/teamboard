package com.teamboard.domain.document;

import java.time.LocalDateTime;

import com.teamboard.domain.project.ProjectRole;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** 문서 API 요청·응답 */
public final class DocumentDto {

    private DocumentDto() {
    }

    public record Summary(
            Long id,
            Long parentId,
            String title,
            String category,
            int sortOrder,
            Long authorId,
            Long lastEditorId,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDateTime contentUpdatedAt) {
    }

    /** 목록 한 줄: 요약 + 댓글 수 */
    public record ListItem(
            Long id,
            Long parentId,
            String title,
            String category,
            int sortOrder,
            Long authorId,
            Long lastEditorId,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDateTime contentUpdatedAt,
            long commentCount) {

        static ListItem of(Summary s, long commentCount) {
            return new ListItem(s.id(), s.parentId(), s.title(), s.category(), s.sortOrder(), s.authorId(),
                    s.lastEditorId(), s.createdAt(), s.updatedAt(), s.contentUpdatedAt(), commentCount);
        }
    }

    public record Detail(
            Long id,
            Long projectId,
            Long parentId,
            String title,
            String category,
            int sortOrder,
            String content,
            Long authorId,
            Long lastEditorId,
            Long version,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            LocalDateTime contentUpdatedAt,
            boolean canEdit,
            boolean canDelete) {

        static Detail of(Document d, ProjectRole role, boolean canDelete) {
            return new Detail(d.getId(), d.getProjectId(), d.getParentId(), d.getTitle(), d.getCategory(),
                    d.getSortOrder(), d.getContent(), d.getAuthorId(), d.getLastEditorId(), d.getVersion(),
                    d.getCreatedAt(), d.getUpdatedAt(), d.getContentUpdatedAt(), role.atLeast(ProjectRole.EDITOR),
                    canDelete);
        }
    }

    public record CreateRequest(
            @NotBlank @Size(max = Document.MAX_TITLE_LENGTH) String title,
            @NotBlank @Size(max = 20) String category,
            Long parentId,
            Long templateId,
            /** 첫 본문(Markdown). 주면 템플릿보다 우선합니다. AI 에이전트가 내용을 채워 만들 때 씁니다. */
            @Size(max = 2_000_000) String markdown) {
    }

    /** 제목·카테고리 수정. 바꾸지 않는 값은 null. version 은 필수(다른 사람이 먼저 고쳤으면 409). */
    public record UpdateRequest(
            @Size(min = 1, max = Document.MAX_TITLE_LENGTH) String title,
            @Size(min = 1, max = 20) String category,
            @NotNull Long version) {
    }

    /** 상위 문서 변경(null 이면 최상위)과 순서 변경 */
    public record MoveRequest(
            Long parentId,
            @NotNull @PositiveOrZero Integer sortOrder) {
    }

    /** 동시 편집 서버 접속권 */
    public record CollabTicket(
            String token,
            String documentName,
            boolean readOnly,
            LocalDateTime expiresAt) {
    }
}
