package com.teamboard.domain.document.template;

import java.time.LocalDateTime;

import com.teamboard.domain.document.DocumentCategory;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class DocumentTemplateDto {

    private DocumentTemplateDto() {
    }

    public record Response(
            Long id,
            String name,
            String description,
            DocumentCategory category,
            String content,
            boolean builtIn,
            Long createdBy,
            LocalDateTime createdAt) {

        static Response of(DocumentTemplate t) {
            return new Response(t.getId(), t.getName(), t.getDescription(), t.getCategory(), t.getContent(),
                    t.isBuiltIn(), t.getCreatedBy(), t.getCreatedAt());
        }
    }

    /** 새 템플릿. sourceDocumentId 를 주면 그 문서의 현재 내용(Markdown)으로 만들고, 아니면 content 를 씁니다. */
    public record CreateRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 300) String description,
            @NotNull DocumentCategory category,
            String content,
            Long sourceDocumentId) {
    }
}
