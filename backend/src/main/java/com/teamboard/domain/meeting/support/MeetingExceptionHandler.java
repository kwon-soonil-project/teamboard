package com.teamboard.domain.meeting.support;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;

import com.teamboard.domain.meeting.MeetingController;

/**
 * 회의 API 오류를 { code, message, details } 로 바꿉니다.
 * TODO(공통 에러 처리 합친 뒤): 공통 핸들러로 옮기고 이 클래스는 지웁니다.
 */
@RestControllerAdvice(assignableTypes = MeetingController.class)
public class MeetingExceptionHandler {

    public record ErrorResponse(String code, String message, Map<String, Object> details) {
    }

    @ExceptionHandler(MeetingApiException.class)
    ResponseEntity<ErrorResponse> handle(MeetingApiException e) {
        return ResponseEntity.status(e.getStatus()).body(new ErrorResponse(e.getCode(), e.getMessage(), e.getDetails()));
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ErrorResponse> handleLock(ObjectOptimisticLockingFailureException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse("MEETING_CONFLICT",
                "다른 사람이 먼저 회의를 바꿨어요. 최신 내용을 확인해 주세요.", Map.of()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e) {
        Map<String, Object> fields = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> fields.putIfAbsent(f.getField(), f.getDefaultMessage()));
        return ResponseEntity.badRequest().body(new ErrorResponse("INVALID_INPUT", "입력값을 확인해 주세요.", fields));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    ResponseEntity<ErrorResponse> handleBadRequest(Exception e) {
        return ResponseEntity.badRequest().body(new ErrorResponse("INVALID_INPUT", "요청 형식을 확인해 주세요.", Map.of()));
    }
}
