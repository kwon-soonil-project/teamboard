package com.teamboard.domain.meeting.recurrence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.teamboard.domain.meeting.recurrence.RecurrenceRule.Frequency;

class RecurrenceRuleTest {

    static LocalDateTime at(String s) {
        return LocalDateTime.parse(s);
    }

    @Test
    @DisplayName("RRULE 문자열을 읽고 같은 형태로 다시 씁니다")
    void parseAndFormat() {
        RecurrenceRule rule = RecurrenceRule.parse("FREQ=WEEKLY;INTERVAL=2;BYDAY=TH,TU");
        assertThat(rule.frequency()).isEqualTo(Frequency.WEEKLY);
        assertThat(rule.interval()).isEqualTo(2);
        assertThat(rule.daysOfWeek()).containsExactlyInAnyOrder(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY);
        assertThat(rule.toRRule()).isEqualTo("FREQ=WEEKLY;INTERVAL=2;BYDAY=TU,TH");
        assertThat(RecurrenceRule.parse("RRULE:FREQ=DAILY").toRRule()).isEqualTo("FREQ=DAILY");
    }

    @Test
    @DisplayName("지원하지 않는 항목이나 잘못된 값은 거절합니다")
    void rejectsUnsupported() {
        assertThatThrownBy(() -> RecurrenceRule.parse("FREQ=YEARLY")).isInstanceOf(InvalidRecurrenceException.class);
        assertThatThrownBy(() -> RecurrenceRule.parse("FREQ=DAILY;COUNT=3")).isInstanceOf(InvalidRecurrenceException.class);
        assertThatThrownBy(() -> RecurrenceRule.parse("FREQ=DAILY;BYDAY=MO")).isInstanceOf(InvalidRecurrenceException.class);
        assertThatThrownBy(() -> RecurrenceRule.parse("FREQ=DAILY;INTERVAL=0")).isInstanceOf(InvalidRecurrenceException.class);
        assertThatThrownBy(() -> RecurrenceRule.parse("BYDAY=MO")).isInstanceOf(InvalidRecurrenceException.class);
    }

    @Test
    @DisplayName("매주 화·목: 기간 안 회차만, 끝날 포함")
    void weeklyByDay() {
        RecurrenceRule rule = new RecurrenceRule(Frequency.WEEKLY, 1, Set.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY));
        LocalDateTime start = at("2026-12-01T10:00"); // 화요일
        var result = rule.occurrences(start, LocalDate.parse("2026-12-15"), at("2026-12-01T00:00"), at("2027-01-01T00:00"));
        assertThat(result).containsExactly(at("2026-12-01T10:00"), at("2026-12-03T10:00"), at("2026-12-08T10:00"),
                at("2026-12-10T10:00"), at("2026-12-15T10:00"));
    }

    @Test
    @DisplayName("격주: 첫 주 기준으로 2주마다, 조회 시작이 늦어도 주기가 맞습니다")
    void biweeklyFromLaterWindow() {
        RecurrenceRule rule = new RecurrenceRule(Frequency.WEEKLY, 2, Set.of());
        LocalDateTime start = at("2026-12-02T14:00"); // 수요일
        var result = rule.occurrences(start, LocalDate.parse("2027-03-01"), at("2027-01-01T00:00"), at("2027-02-01T00:00"));
        assertThat(result).containsExactly(at("2027-01-13T14:00"), at("2027-01-27T14:00"));
    }

    @Test
    @DisplayName("매일 3일 간격, 첫 회차보다 앞은 나오지 않습니다")
    void dailyInterval() {
        RecurrenceRule rule = new RecurrenceRule(Frequency.DAILY, 3, Set.of());
        var result = rule.occurrences(at("2026-12-10T09:00"), LocalDate.parse("2026-12-20"),
                at("2026-12-01T00:00"), at("2026-12-17T00:00"));
        assertThat(result).containsExactly(at("2026-12-10T09:00"), at("2026-12-13T09:00"), at("2026-12-16T09:00"));
    }

    @Test
    @DisplayName("매월 31일: 31일이 없는 달은 건너뜁니다")
    void monthlySkipsShortMonths() {
        RecurrenceRule rule = new RecurrenceRule(Frequency.MONTHLY, 1, Set.of());
        var result = rule.occurrences(at("2027-01-31T10:00"), LocalDate.parse("2027-06-30"),
                at("2027-01-01T00:00"), at("2027-07-01T00:00"));
        assertThat(result).containsExactly(at("2027-01-31T10:00"), at("2027-03-31T10:00"), at("2027-05-31T10:00"));
    }

    @Test
    @DisplayName("회차 여부와 첫 회차 요일 검사")
    void occurrenceChecks() {
        RecurrenceRule rule = new RecurrenceRule(Frequency.WEEKLY, 1, Set.of(DayOfWeek.MONDAY));
        LocalDateTime start = at("2026-12-07T10:00"); // 월요일
        LocalDate until = LocalDate.parse("2026-12-31");
        assertThat(rule.isOccurrence(start, until, at("2026-12-14T10:00"))).isTrue();
        assertThat(rule.isOccurrence(start, until, at("2026-12-14T11:00"))).isFalse();
        assertThat(rule.isOccurrence(start, until, at("2027-01-04T10:00"))).isFalse();
        assertThat(rule.acceptsStart(LocalDate.parse("2026-12-08"))).isFalse();
        assertThat(rule.acceptsStart(LocalDate.parse("2026-12-07"))).isTrue();
    }
}
