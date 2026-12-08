package com.teamboard.domain.document.collab;

import java.util.List;

import jakarta.validation.constraints.NotBlank;

/** collab 서버 ↔ Spring 내부 API 요청·응답 */
public final class CollabInternalDto {

    private CollabInternalDto() {
    }

    public record AuthRequest(@NotBlank String token, @NotBlank String documentName) {
    }

    public record AuthResponse(Long userId, Long documentId, Long projectId, boolean readOnly) {
    }

    /** state: Yjs 업데이트(base64). 아직 한 번도 편집하지 않은 문서는 null 이고, 이때 markdown(템플릿 내용 등)으로 시작합니다. */
    public record StateResponse(Long documentId, String title, String state, String markdown) {
    }

    /** editorIds: 지난 저장 뒤 이 문서를 고친 사용자들(마지막이 가장 최근) */
    public record StoreRequest(@NotBlank String state, String markdown, List<Long> editorIds) {
    }
}
