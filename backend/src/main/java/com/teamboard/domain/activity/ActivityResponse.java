package com.teamboard.domain.activity;

import java.time.LocalDateTime;

import com.teamboard.domain.user.AccountType;

/**
 * 활동 한 줄. 목록 API 응답이자 실시간 ACTIVITY_CREATED 이벤트의 payload.
 *
 * @param summary     행위자 이름을 뺀 문장 (예: "작업 상태를 '완료'로 바꿨습니다")
 * @param projectName 여러 프로젝트를 섞어 보여 주는 목록(/api/v1/activities)에서만 채웁니다
 * @param replacedId  실시간 이벤트에서만: 같은 사람의 잦은 변경을 합치며 지운 이전 줄 id. 화면에서 그 줄을 빼면 됩니다
 */
public record ActivityResponse(
        Long id,
        Long projectId,
        String projectName,
        ActivityAction action,
        ActivityTargetType targetType,
        Long targetId,
        String targetTitle,
        String detail,
        String summary,
        Actor actor,
        LocalDateTime occurredAt,
        Long replacedId) {

    /** 행위자. accountType 이 AGENT 면 화면에 "AI" 배지를 답니다. 지워진 사용자·시스템이면 name 이 null. */
    public record Actor(Long id, String name, AccountType accountType) {
    }

    public record Page(java.util.List<ActivityResponse> items, Long nextCursor) {
    }
}
