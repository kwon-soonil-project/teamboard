package com.teamboard.domain.meeting.recurrence;

/** 반복 규칙이 잘못됐을 때. API 에서는 400 MEETING_INVALID_RECURRENCE 로 바뀝니다. */
public class InvalidRecurrenceException extends RuntimeException {
    public InvalidRecurrenceException(String message) {
        super(message);
    }
}
