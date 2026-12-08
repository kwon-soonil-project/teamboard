package com.teamboard.global.realtime;

/** [임시] 실시간·알림 PR이 합쳐지면 그쪽 파일로 바뀝니다. 작업·마일스톤에 쓰는 것만 둡니다. */
public final class ProjectEventTypes {

    public static final String TASK_CREATED = "TASK_CREATED";
    public static final String TASK_UPDATED = "TASK_UPDATED";
    public static final String TASK_MOVED = "TASK_MOVED";
    public static final String TASK_DELETED = "TASK_DELETED";
    public static final String MILESTONE_CREATED = "MILESTONE_CREATED";
    public static final String MILESTONE_UPDATED = "MILESTONE_UPDATED";
    public static final String MILESTONE_DELETED = "MILESTONE_DELETED";

    private ProjectEventTypes() {
    }
}
