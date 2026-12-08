package com.teamboard.global.error;

import java.util.Map;

import lombok.Getter;

/**
 * 서비스에서 던지는 예외. GlobalExceptionHandler 가 {@code {code, message, details}} 형식으로 바꿔 응답합니다.
 * <pre>throw new ApiException(ErrorCode.NOT_FOUND);</pre>
 */
@Getter
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;
    private final transient Map<String, Object> details;

    public ApiException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage(), null);
    }

    public ApiException(ErrorCode errorCode, String message) {
        this(errorCode, message, null);
    }

    public ApiException(ErrorCode errorCode, String message, Map<String, Object> details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details;
    }
}
