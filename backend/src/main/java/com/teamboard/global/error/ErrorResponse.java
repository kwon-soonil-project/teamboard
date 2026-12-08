package com.teamboard.global.error;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/** 공통 에러 응답 본문: {@code { "code": "TASK_CONFLICT", "message": "...", "details": {...} }} */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String code, String message, Map<String, Object> details) {

    public static ErrorResponse of(ErrorCode errorCode) {
        return new ErrorResponse(errorCode.name(), errorCode.getMessage(), null);
    }

    public static ErrorResponse of(ErrorCode errorCode, String message, Map<String, Object> details) {
        return new ErrorResponse(errorCode.name(), message, details);
    }
}
