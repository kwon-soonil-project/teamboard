package com.teamboard.global.realtime;

/**
 * 실시간 이벤트 type 이름 모음.
 * <p>
 * 문자열이므로 여기에 없는 이름도 쓸 수 있지만, 프론트와 맞추기 쉽도록 새 이름은 여기에 추가해 주세요.
 * 규칙: {@code 대상_CREATED / _UPDATED / _DELETED}, 특수 동작은 {@code 대상_동작}.
 */
public final class ProjectEventTypes {

    private ProjectEventTypes() {
    }

    // 작업·마일스톤
    public static final String TASK_CREATED = "TASK_CREATED";
    public static final String TASK_UPDATED = "TASK_UPDATED";
    public static final String TASK_MOVED = "TASK_MOVED";
    public static final String TASK_DELETED = "TASK_DELETED";
    public static final String MILESTONE_CREATED = "MILESTONE_CREATED";
    public static final String MILESTONE_UPDATED = "MILESTONE_UPDATED";
    public static final String MILESTONE_DELETED = "MILESTONE_DELETED";
    public static final String LABEL_CREATED = "LABEL_CREATED";
    public static final String LABEL_UPDATED = "LABEL_UPDATED";
    public static final String LABEL_DELETED = "LABEL_DELETED";

    // 회의
    public static final String MEETING_CREATED = "MEETING_CREATED";
    public static final String MEETING_UPDATED = "MEETING_UPDATED";
    public static final String MEETING_DELETED = "MEETING_DELETED";
    public static final String MEETING_RESPONSE_UPDATED = "MEETING_RESPONSE_UPDATED";

    // 문서 (목록·제목. 본문은 collab 서버가 동기화)
    public static final String DOCUMENT_CREATED = "DOCUMENT_CREATED";
    public static final String DOCUMENT_UPDATED = "DOCUMENT_UPDATED";
    public static final String DOCUMENT_MOVED = "DOCUMENT_MOVED";
    public static final String DOCUMENT_DELETED = "DOCUMENT_DELETED";

    // 댓글
    public static final String COMMENT_CREATED = "COMMENT_CREATED";
    public static final String COMMENT_UPDATED = "COMMENT_UPDATED";
    public static final String COMMENT_DELETED = "COMMENT_DELETED";

    // 프로젝트·멤버
    public static final String PROJECT_UPDATED = "PROJECT_UPDATED";
    public static final String PROJECT_DELETED = "PROJECT_DELETED";
    public static final String MEMBER_CHANGED = "MEMBER_CHANGED";
    public static final String MEMBER_REMOVED = "MEMBER_REMOVED";

    // 활동 피드
    public static final String ACTIVITY_CREATED = "ACTIVITY_CREATED";
}
