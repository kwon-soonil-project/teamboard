package com.teamboard.domain.meeting.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import com.teamboard.domain.meeting.Meeting;
import com.teamboard.domain.meeting.recurrence.RecurrenceRule;

import jakarta.validation.constraints.NotNull;

/**
 * 반복 설정. 예) 격주 화·목, 3월 31일까지:
 * { "frequency": "WEEKLY", "interval": 2, "daysOfWeek": ["TUESDAY","THURSDAY"], "until": "2027-03-31" }
 *
 * @param rrule 응답에만 채움 (저장된 RRULE 문자열)
 */
public record RecurrenceDto(
        @NotNull RecurrenceRule.Frequency frequency,
        Integer interval,
        List<DayOfWeek> daysOfWeek,
        @NotNull LocalDate until,
        String rrule) {

    public RecurrenceRule toRule() {
        return new RecurrenceRule(frequency, interval == null ? 1 : interval,
                daysOfWeek == null ? Set.of() : Set.copyOf(daysOfWeek));
    }

    public static RecurrenceDto from(Meeting m) {
        return m.rule().map(r -> new RecurrenceDto(r.frequency(), r.interval(),
                r.daysOfWeek().stream().sorted().toList(), m.getRecurrenceUntil(), m.getRecurrenceRule()))
                .orElse(null);
    }
}
