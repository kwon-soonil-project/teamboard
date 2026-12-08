package com.teamboard.domain.activity;

/**
 * 활동 종류. 대상 종류와 화면에 보일 문장(행위자 이름을 뺀 부분)을 함께 가집니다.
 * <p>
 * {@code merge} 가 true 인 활동은 같은 사람이 같은 대상에 {@link ActivityLogService#MERGE_WINDOW} 안에
 * 다시 하면 새 줄을 쌓지 않고 마지막 줄을 새 것으로 바꿉니다. (문서 타이핑처럼 잦은 변경이 목록을 덮지 않게)
 */
public enum ActivityAction {
    PROJECT_CREATED(ActivityTargetType.PROJECT, false),
    PROJECT_UPDATED(ActivityTargetType.PROJECT, true),

    TASK_CREATED(ActivityTargetType.TASK, false),
    TASK_UPDATED(ActivityTargetType.TASK, true),
    TASK_STATUS_CHANGED(ActivityTargetType.TASK, false),
    TASK_DELETED(ActivityTargetType.TASK, false),
    /** 작업에 댓글 (targetId 는 작업 id) */
    TASK_COMMENTED(ActivityTargetType.TASK, false),

    MILESTONE_CREATED(ActivityTargetType.MILESTONE, false),
    MILESTONE_UPDATED(ActivityTargetType.MILESTONE, true),
    MILESTONE_DELETED(ActivityTargetType.MILESTONE, false),

    DOCUMENT_CREATED(ActivityTargetType.DOCUMENT, false),
    /** 제목·분류 등 문서 정보 수정 */
    DOCUMENT_UPDATED(ActivityTargetType.DOCUMENT, true),
    /** 본문 편집 (동시 편집 서버가 저장할 때) */
    DOCUMENT_EDITED(ActivityTargetType.DOCUMENT, true),
    DOCUMENT_MOVED(ActivityTargetType.DOCUMENT, true),
    DOCUMENT_DELETED(ActivityTargetType.DOCUMENT, false),
    /** 문서에 댓글 (targetId 는 문서 id) */
    DOCUMENT_COMMENTED(ActivityTargetType.DOCUMENT, false),

    MEETING_CREATED(ActivityTargetType.MEETING, false),
    MEETING_UPDATED(ActivityTargetType.MEETING, true),
    /** 회차 하나 또는 이후 회차 취소. detail 에 회차 시작 시각 */
    MEETING_CANCELLED(ActivityTargetType.MEETING, false),
    MEETING_DELETED(ActivityTargetType.MEETING, false),

    /** targetId 는 사용자 id, detail 은 역할 */
    MEMBER_ADDED(ActivityTargetType.MEMBER, false),
    MEMBER_ROLE_CHANGED(ActivityTargetType.MEMBER, false),
    MEMBER_REMOVED(ActivityTargetType.MEMBER, false),
    /** 스스로 나감 */
    MEMBER_LEFT(ActivityTargetType.MEMBER, false);

    private final ActivityTargetType targetType;
    private final boolean merge;

    ActivityAction(ActivityTargetType targetType, boolean merge) {
        this.targetType = targetType;
        this.merge = merge;
    }

    public ActivityTargetType targetType() {
        return targetType;
    }

    public boolean merge() {
        return merge;
    }
}
