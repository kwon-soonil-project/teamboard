package com.teamboard.global.error;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * API 에러 코드. 응답 본문의 code 에 enum 이름이 그대로 들어갑니다.
 * 기능별로 필요한 코드는 여기에 추가해 주세요.
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // 공통
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없습니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "대상을 찾을 수 없습니다."),
    CONFLICT(HttpStatus.CONFLICT, "다른 변경과 충돌했습니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다."),

    // 인증·사용자
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 가입된 이메일입니다."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "토큰이 유효하지 않거나 만료되었습니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요."),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다."),
    // 팀·프로젝트·초대
    TEAM_NOT_FOUND(HttpStatus.NOT_FOUND, "팀을 찾을 수 없습니다."),
    TEAM_MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "팀원을 찾을 수 없습니다."),
    TEAM_OWNER_CANNOT_LEAVE(HttpStatus.CONFLICT, "팀 OWNER는 소유권을 넘긴 뒤에 나갈 수 있습니다."),
    ALREADY_TEAM_MEMBER(HttpStatus.CONFLICT, "이미 팀에 속한 사용자입니다."),
    NOT_TEAM_MEMBER(HttpStatus.BAD_REQUEST, "같은 팀의 팀원만 프로젝트에 추가할 수 있습니다."),
    PROJECT_NOT_FOUND(HttpStatus.NOT_FOUND, "프로젝트를 찾을 수 없습니다."),
    PROJECT_MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "프로젝트 멤버를 찾을 수 없습니다."),
    PROJECT_ARCHIVED(HttpStatus.FORBIDDEN, "보관된 프로젝트는 읽기 전용입니다. 보관을 풀면 고칠 수 있어요."),
    PROJECT_NOT_IN_TRASH(HttpStatus.CONFLICT, "휴지통에 있는 프로젝트만 영구 삭제할 수 있습니다."),
    PROJECT_NAME_MISMATCH(HttpStatus.BAD_REQUEST, "프로젝트 이름이 일치하지 않습니다."),
    LAST_PROJECT_MANAGER(HttpStatus.CONFLICT, "프로젝트에는 MANAGER가 한 명 이상 있어야 합니다."),
    INVITATION_NOT_FOUND(HttpStatus.NOT_FOUND, "초대를 찾을 수 없습니다."),
    INVITATION_EXPIRED(HttpStatus.GONE, "만료되었거나 더 이상 쓸 수 없는 초대입니다."),
    INVITATION_EMAIL_MISMATCH(HttpStatus.FORBIDDEN, "초대받은 이메일 계정으로 로그인해야 수락할 수 있습니다."),

    // 회의
    MEETING_NOT_FOUND(HttpStatus.NOT_FOUND, "회의를 찾을 수 없습니다."),
    MEETING_OCCURRENCE_NOT_FOUND(HttpStatus.NOT_FOUND, "그 시각에 시작하는 회차가 없습니다."),
    MEETING_CONFLICT(HttpStatus.CONFLICT, "다른 사람이 먼저 회의를 바꿨습니다. 최신 내용을 확인해 주세요."),
    MEETING_INVALID_TIME(HttpStatus.BAD_REQUEST, "회의 시각이 올바르지 않습니다."),
    MEETING_INVALID_RECURRENCE(HttpStatus.BAD_REQUEST, "반복 규칙이 올바르지 않습니다."),
    MEETING_INVALID_RANGE(HttpStatus.BAD_REQUEST, "조회 기간이 올바르지 않습니다."),
    MEETING_SCOPE_REQUIRED(HttpStatus.BAD_REQUEST, "반복 회의는 범위(scope: THIS, FOLLOWING, ALL)를 정해 주세요."),
    MEETING_OCCURRENCE_REQUIRED(HttpStatus.BAD_REQUEST, "바꿀 회차(occurrence: 원래 시작 시각)를 알려 주세요."),
    MEETING_INVALID_SCOPE(HttpStatus.BAD_REQUEST, "반복 규칙과 참석자는 한 회차만 바꿀 수 없습니다."),
    MEETING_OCCURRENCE_CANCELLED(HttpStatus.BAD_REQUEST, "취소된 회차는 바꿀 수 없습니다."),
    MEETING_INVALID_RESPONSE(HttpStatus.BAD_REQUEST, "참석, 불참, 미정 중 하나로 답해 주세요."),
    MEETING_ATTENDEE_NOT_MEMBER(HttpStatus.BAD_REQUEST, "프로젝트 멤버만 참석자로 넣을 수 있습니다."),
    MEETING_NOT_ATTENDEE(HttpStatus.FORBIDDEN, "이 회의의 참석자가 아닙니다."),
    MEETING_MINUTES_INVALID(HttpStatus.BAD_REQUEST, "같은 프로젝트의 문서만 회의록으로 연결할 수 있습니다."),
    MEETING_MINUTES_EXISTS(HttpStatus.CONFLICT, "이미 회의록이 연결돼 있습니다."),

    // 작업·마일스톤
    TASK_NOT_FOUND(HttpStatus.NOT_FOUND, "작업을 찾을 수 없습니다."),
    TASK_CONFLICT(HttpStatus.CONFLICT, "다른 사람이 먼저 작업을 수정했습니다. 최신 내용을 확인해 주세요."),
    MILESTONE_NOT_FOUND(HttpStatus.NOT_FOUND, "마일스톤을 찾을 수 없습니다."),
    LABEL_NOT_FOUND(HttpStatus.NOT_FOUND, "라벨을 찾을 수 없습니다."),
    LABEL_DUPLICATE(HttpStatus.CONFLICT, "같은 이름의 라벨이 이미 있습니다."),
    MILESTONE_CONFLICT(HttpStatus.CONFLICT, "다른 사람이 먼저 마일스톤을 수정했습니다."),

    // 문서
    DOCUMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "문서를 찾을 수 없습니다."),
    DOCUMENT_CONFLICT(HttpStatus.CONFLICT, "다른 사람이 먼저 수정했습니다. 새로고침 후 다시 시도해 주세요."),
    INVALID_DOCUMENT_PARENT(HttpStatus.BAD_REQUEST, "상위 문서로 지정할 수 없습니다."),
    DOCUMENT_CATEGORY_NOT_FOUND(HttpStatus.BAD_REQUEST, "이 팀에 없는 문서 카테고리입니다."),
    DOCUMENT_CATEGORY_DUPLICATE(HttpStatus.CONFLICT, "같은 이름의 카테고리가 이미 있습니다."),
    REVISION_NOT_FOUND(HttpStatus.NOT_FOUND, "버전을 찾을 수 없습니다."),
    TEMPLATE_NOT_FOUND(HttpStatus.NOT_FOUND, "템플릿을 찾을 수 없습니다."),
    ATTACHMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "첨부파일을 찾을 수 없습니다."),
    ATTACHMENT_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "첨부파일은 1개당 20MB까지 올릴 수 있습니다."),
    STORAGE_ERROR(HttpStatus.BAD_GATEWAY, "파일 저장소에 연결하지 못했습니다. 잠시 뒤 다시 시도해 주세요."),

    // 댓글
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "댓글을 찾을 수 없습니다."),

    // AI 에이전트
    AGENT_NOT_FOUND(HttpStatus.NOT_FOUND, "에이전트를 찾을 수 없습니다."),
    AGENT_KEY_NOT_FOUND(HttpStatus.NOT_FOUND, "API 키를 찾을 수 없습니다."),
    AGENT_FORBIDDEN(HttpStatus.FORBIDDEN, "AI 에이전트는 이 기능을 쓸 수 없습니다."),
    AGENT_ROLE_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "AI 에이전트는 팀 MEMBER, 프로젝트 EDITOR·VIEWER 역할만 받을 수 있습니다."),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "요청이 너무 많습니다. 잠시 뒤 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String message;
}
