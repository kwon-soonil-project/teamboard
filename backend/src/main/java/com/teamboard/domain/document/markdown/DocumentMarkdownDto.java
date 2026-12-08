package com.teamboard.domain.document.markdown;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 문서 본문을 Markdown 으로 읽고 고치는 API 의 요청·응답 (AI 에이전트·외부 도구용). */
public final class DocumentMarkdownDto {

    /** Markdown 본문 한도 (약 2MB) */
    public static final int MAX_MARKDOWN = 2_000_000;

    private DocumentMarkdownDto() {
    }

    /**
     * @param revision 지금 본문의 지문(SHA-256 앞 16자). 고칠 때 baseRevision 으로 돌려주면
     *                 그 사이 누가 고쳤는지 확인합니다.
     */
    public record Response(
            Long documentId,
            String title,
            String markdown,
            String revision,
            Long lastEditorId,
            LocalDateTime contentUpdatedAt) {
    }

    public record ReplaceRequest(
            @NotNull @Size(max = MAX_MARKDOWN) String markdown,
            @NotBlank String baseRevision) {
    }

    public record AppendRequest(@NotBlank @Size(max = MAX_MARKDOWN) String markdown) {
    }
}
