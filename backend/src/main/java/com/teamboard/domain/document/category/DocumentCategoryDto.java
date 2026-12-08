package com.teamboard.domain.document.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class DocumentCategoryDto {

    private DocumentCategoryDto() {
    }

    /** code: 문서에 저장되는 값, name: 화면에 보이는 이름, builtIn: 기본 카테고리 여부 */
    public record Response(String code, String name, boolean builtIn, int sortOrder) {
    }

    public record NameRequest(@NotBlank @Size(max = TeamDocumentCategory.MAX_NAME_LENGTH) String name) {
    }
}
