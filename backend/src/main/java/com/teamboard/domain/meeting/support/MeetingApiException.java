package com.teamboard.domain.meeting.support;

import java.util.Map;

import org.springframework.http.HttpStatus;

import lombok.Getter;

/**
 * 회의 API 오류. 응답은 설계 문서의 { code, message, details } 형식입니다.
 * TODO(팀·프로젝트 PR 합친 뒤): 공통 com.teamboard.global.error.ApiException 으로 바꿉니다.
 */
@Getter
public class MeetingApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Map<String, Object> details;

    public MeetingApiException(HttpStatus status, String code, String message) {
        this(status, code, message, Map.of());
    }

    public MeetingApiException(HttpStatus status, String code, String message, Map<String, Object> details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details;
    }

    public static MeetingApiException notFound() {
        return new MeetingApiException(HttpStatus.NOT_FOUND, "MEETING_NOT_FOUND", "회의를 찾을 수 없어요.");
    }

    public static MeetingApiException badRequest(String code, String message) {
        return new MeetingApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    public static MeetingApiException forbidden(String message) {
        return new MeetingApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }

    public static MeetingApiException conflict(long currentVersion) {
        return new MeetingApiException(HttpStatus.CONFLICT, "MEETING_CONFLICT",
                "다른 사람이 먼저 회의를 바꿨어요. 최신 내용을 확인해 주세요.",
                Map.of("currentVersion", currentVersion));
    }
}
