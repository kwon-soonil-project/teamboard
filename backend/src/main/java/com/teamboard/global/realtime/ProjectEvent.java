package com.teamboard.global.realtime;

import java.time.Instant;

/**
 * 프로젝트 화면을 보고 있는 팀원에게 보내는 변경 이벤트.
 * <p>
 * {@code /topic/projects/{projectId}} 로 이 모양 그대로 JSON 이 나갑니다.
 *
 * @param type       이벤트 종류. {@code 대상_동작} 형식의 대문자 문자열 (예: TASK_UPDATED). {@link ProjectEventTypes} 참고
 * @param projectId  프로젝트 id
 * @param targetId   바뀐 대상(작업·회의·문서 등)의 id. 없으면 null
 * @param version    대상의 @Version 값. 프론트는 자기 값보다 작으면 무시합니다. 없으면 null
 * @param actorId    바꾼 사람 id. 프론트는 내 변경이면 무시할 수 있습니다. 시스템 변경이면 null
 * @param payload    화면 갱신에 필요한 데이터(보통 응답 DTO). 삭제 이벤트면 null 가능
 * @param occurredAt 발행 시각
 */
public record ProjectEvent(
        String type,
        Long projectId,
        Long targetId,
        Long version,
        Long actorId,
        Object payload,
        Instant occurredAt) {
}
