package com.teamboard.global.error;

import org.springframework.http.HttpStatus;

/**
 * 공통 에러 코드. [임시] 로그인 PR의 파일과 합치면서 작업·마일스톤 코드를 옮겨 붙입니다.
 */
public enum ErrorCode {
    INVALID_INPUT(HttpStatus.BAD_REQUEST),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED),
    FORBIDDEN(HttpStatus.FORBIDDEN),
    PROJECT_NOT_FOUND(HttpStatus.NOT_FOUND),

    // 작업·마일스톤
    TASK_NOT_FOUND(HttpStatus.NOT_FOUND),
    TASK_CONFLICT(HttpStatus.CONFLICT),
    MILESTONE_NOT_FOUND(HttpStatus.NOT_FOUND),
    MILESTONE_CONFLICT(HttpStatus.CONFLICT);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
