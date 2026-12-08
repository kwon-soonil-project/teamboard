package com.teamboard.domain.activity;

import java.util.Map;

/** 활동 종류 + detail 을 화면에 보일 한국어 문장으로 바꿉니다. */
final class ActivitySummaries {

    private static final Map<String, String> TASK_STATUS = Map.of(
            "TODO", "'할 일'로", "IN_PROGRESS", "'진행 중'으로", "REVIEW", "'검토'로", "DONE", "'완료'로");
    private static final Map<String, String> ROLE = Map.of(
            "MANAGER", "관리자로", "EDITOR", "편집자로", "VIEWER", "뷰어로");

    private ActivitySummaries() {
    }

    static String of(ActivityAction action, String detail) {
        return switch (action) {
            case PROJECT_CREATED -> "프로젝트를 만들었습니다";
            case PROJECT_UPDATED -> "프로젝트 정보를 수정했습니다";
            case TASK_CREATED -> "작업을 만들었습니다";
            case TASK_UPDATED -> "작업을 수정했습니다";
            case TASK_STATUS_CHANGED -> "작업 상태를 " + TASK_STATUS.getOrDefault(detail, "'" + detail + "'(으)로")
                    + " 바꿨습니다";
            case TASK_DELETED -> "작업을 삭제했습니다";
            case TASK_COMMENTED -> "작업에 댓글을 남겼습니다";
            case MILESTONE_CREATED -> "마일스톤을 만들었습니다";
            case MILESTONE_UPDATED -> "마일스톤을 수정했습니다";
            case MILESTONE_DELETED -> "마일스톤을 삭제했습니다";
            case DOCUMENT_CREATED -> "문서를 만들었습니다";
            case DOCUMENT_UPDATED -> "문서 정보를 수정했습니다";
            case DOCUMENT_EDITED -> "문서를 편집했습니다";
            case DOCUMENT_MOVED -> "문서 위치를 옮겼습니다";
            case DOCUMENT_DELETED -> "문서를 삭제했습니다";
            case DOCUMENT_COMMENTED -> "문서에 댓글을 남겼습니다";
            case MEETING_CREATED -> "회의를 등록했습니다";
            case MEETING_UPDATED -> withDetail("회의를 수정했습니다", detail);
            case MEETING_CANCELLED -> withDetail("회의를 취소했습니다", detail);
            case MEETING_DELETED -> "회의를 삭제했습니다";
            case MEMBER_ADDED -> "멤버를 " + ROLE.getOrDefault(detail, "") + " 추가했습니다";
            case MEMBER_ROLE_CHANGED -> "멤버 역할을 " + ROLE.getOrDefault(detail, "") + " 바꿨습니다";
            case MEMBER_REMOVED -> "멤버를 프로젝트에서 제외했습니다";
            case MEMBER_LEFT -> "프로젝트에서 나갔습니다";
        };
    }

    private static String withDetail(String text, String detail) {
        return detail == null ? text : text + " (" + detail + ")";
    }
}
