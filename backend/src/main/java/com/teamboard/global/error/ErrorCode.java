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
    LAST_PROJECT_MANAGER(HttpStatus.CONFLICT, "프로젝트에는 MANAGER가 한 명 이상 있어야 합니다."),
    INVITATION_NOT_FOUND(HttpStatus.NOT_FOUND, "초대를 찾을 수 없습니다."),
    INVITATION_EXPIRED(HttpStatus.GONE, "만료되었거나 더 이상 쓸 수 없는 초대입니다."),
    INVITATION_EMAIL_MISMATCH(HttpStatus.FORBIDDEN, "초대받은 이메일 계정으로 로그인해야 수락할 수 있습니다."),

    // 문서
    DOCUMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "문서를 찾을 수 없습니다."),
    DOCUMENT_CONFLICT(HttpStatus.CONFLICT, "다른 사람이 먼저 수정했습니다. 새로고침 후 다시 시도해 주세요."),
    INVALID_DOCUMENT_PARENT(HttpStatus.BAD_REQUEST, "상위 문서로 지정할 수 없습니다."),
    REVISION_NOT_FOUND(HttpStatus.NOT_FOUND, "버전을 찾을 수 없습니다."),
    TEMPLATE_NOT_FOUND(HttpStatus.NOT_FOUND, "템플릿을 찾을 수 없습니다."),
    ATTACHMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "첨부파일을 찾을 수 없습니다."),
    ATTACHMENT_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "첨부파일은 1개당 20MB까지 올릴 수 있습니다."),
    STORAGE_ERROR(HttpStatus.BAD_GATEWAY, "파일 저장소에 연결하지 못했습니다. 잠시 뒤 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String message;
}
