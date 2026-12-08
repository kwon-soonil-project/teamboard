package com.teamboard.domain.meeting.recurrence;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * 반복 회의 규칙. 표준 RRULE 중 회의 등록 화면에서 쓰는 부분만 다룹니다.
 * <ul>
 *   <li>FREQ: DAILY, WEEKLY, MONTHLY</li>
 *   <li>INTERVAL: 1 이상 (기본 1)</li>
 *   <li>BYDAY: WEEKLY 에서만, 예) MO,WE,FR (없으면 첫 회차의 요일)</li>
 * </ul>
 * 끝날(UNTIL)은 RRULE 문자열이 아니라 meetings.recurrence_until 컬럼에 따로 둡니다.
 * MONTHLY 는 첫 회차의 날짜(예: 31일)를 따르고, 그 날짜가 없는 달은 건너뜁니다 (RFC 5545 와 같음).
 */
public record RecurrenceRule(Frequency frequency, int interval, Set<DayOfWeek> daysOfWeek) {

    public enum Frequency { DAILY, WEEKLY, MONTHLY }

    private static final Map<String, DayOfWeek> RRULE_DAYS = Map.of(
            "MO", DayOfWeek.MONDAY, "TU", DayOfWeek.TUESDAY, "WE", DayOfWeek.WEDNESDAY,
            "TH", DayOfWeek.THURSDAY, "FR", DayOfWeek.FRIDAY, "SA", DayOfWeek.SATURDAY, "SU", DayOfWeek.SUNDAY);

    public static final int MAX_INTERVAL = 99;

    public RecurrenceRule {
        if (frequency == null) {
            throw new InvalidRecurrenceException("반복 주기를 정해 주세요.");
        }
        if (interval < 1 || interval > MAX_INTERVAL) {
            throw new InvalidRecurrenceException("반복 간격은 1~" + MAX_INTERVAL + " 사이여야 해요.");
        }
        if (daysOfWeek == null || daysOfWeek.isEmpty()) {
            daysOfWeek = Set.of();
        } else {
            if (frequency != Frequency.WEEKLY) {
                throw new InvalidRecurrenceException("요일 지정은 매주 반복에서만 쓸 수 있어요.");
            }
            daysOfWeek = Set.copyOf(EnumSet.copyOf(daysOfWeek));
        }
    }

    /** "FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,WE" 형태를 읽습니다. */
    public static RecurrenceRule parse(String rrule) {
        if (rrule == null || rrule.isBlank()) {
            throw new InvalidRecurrenceException("반복 규칙이 비어 있어요.");
        }
        Frequency freq = null;
        int interval = 1;
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        String body = rrule.trim();
        if (body.toUpperCase(Locale.ROOT).startsWith("RRULE:")) {
            body = body.substring(6);
        }
        for (String part : body.split(";")) {
            if (part.isBlank()) {
                continue;
            }
            String[] kv = part.split("=", 2);
            if (kv.length != 2) {
                throw new InvalidRecurrenceException("반복 규칙 형식이 잘못됐어요: " + part);
            }
            String key = kv[0].trim().toUpperCase(Locale.ROOT);
            String value = kv[1].trim().toUpperCase(Locale.ROOT);
            switch (key) {
                case "FREQ" -> {
                    try {
                        freq = Frequency.valueOf(value);
                    } catch (IllegalArgumentException e) {
                        throw new InvalidRecurrenceException("지원하지 않는 반복 주기예요: " + value);
                    }
                }
                case "INTERVAL" -> {
                    try {
                        interval = Integer.parseInt(value);
                    } catch (NumberFormatException e) {
                        throw new InvalidRecurrenceException("반복 간격이 숫자가 아니에요: " + value);
                    }
                }
                case "BYDAY" -> {
                    for (String d : value.split(",")) {
                        DayOfWeek day = RRULE_DAYS.get(d.trim());
                        if (day == null) {
                            throw new InvalidRecurrenceException("요일 형식이 잘못됐어요: " + d);
                        }
                        days.add(day);
                    }
                }
                default -> throw new InvalidRecurrenceException("지원하지 않는 반복 항목이에요: " + key);
            }
        }
        return new RecurrenceRule(freq, interval, days);
    }

    /** 저장용 RRULE 문자열. 같은 규칙이면 항상 같은 문자열이 나옵니다. */
    public String toRRule() {
        StringBuilder sb = new StringBuilder("FREQ=").append(frequency.name());
        if (interval != 1) {
            sb.append(";INTERVAL=").append(interval);
        }
        if (!daysOfWeek.isEmpty()) {
            sb.append(";BYDAY=").append(daysOfWeek.stream().sorted()
                    .map(d -> d.name().substring(0, 2)).collect(Collectors.joining(",")));
        }
        return sb.toString();
    }

    /** WEEKLY 에서 실제로 쓰는 요일 (지정이 없으면 첫 회차의 요일). */
    public Set<DayOfWeek> effectiveDays(LocalDate seriesStart) {
        return daysOfWeek.isEmpty() ? Set.of(seriesStart.getDayOfWeek()) : daysOfWeek;
    }

    /** 첫 회차 날짜가 이 규칙의 회차인지 (예: 매주 화·목인데 수요일에 시작하면 안 됨). */
    public boolean acceptsStart(LocalDate seriesStart) {
        return frequency != Frequency.WEEKLY || effectiveDays(seriesStart).contains(seriesStart.getDayOfWeek());
    }

    /**
     * 회차 시작 시각들을 순서대로 펼칩니다.
     *
     * @param seriesStart 첫 회차 시작 시각
     * @param until       반복 끝날(포함)
     * @param from        이 시각 이후(포함)에 시작하는 회차만
     * @param to          이 시각 이전(제외)에 시작하는 회차만
     */
    public List<LocalDateTime> occurrences(LocalDateTime seriesStart, LocalDate until,
                                           LocalDateTime from, LocalDateTime to) {
        List<LocalDateTime> result = new ArrayList<>();
        LocalDate last = until;
        LocalDate toDate = to.toLocalDate();
        if (toDate.isBefore(last)) {
            last = toDate;
        }
        LocalDate fromDate = from.toLocalDate();
        LocalDate first = seriesStart.toLocalDate();
        Consumer<LocalDate> emit = date -> {
            LocalDateTime start = date.atTime(seriesStart.toLocalTime());
            if (!start.isBefore(seriesStart) && !start.isBefore(from) && start.isBefore(to)) {
                result.add(start);
            }
        };
        switch (frequency) {
            case DAILY -> {
                long skip = Math.max(0, ChronoUnit.DAYS.between(first, fromDate) / interval);
                for (LocalDate d = first.plusDays(skip * interval); !d.isAfter(last); d = d.plusDays(interval)) {
                    emit.accept(d);
                }
            }
            case WEEKLY -> {
                Set<DayOfWeek> days = effectiveDays(first);
                LocalDate firstWeek = first.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                LocalDate fromWeek = fromDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                long skip = Math.max(0, ChronoUnit.WEEKS.between(firstWeek, fromWeek) / interval);
                for (LocalDate week = firstWeek.plusWeeks(skip * interval); !week.isAfter(last);
                     week = week.plusWeeks(interval)) {
                    for (int i = 0; i < 7; i++) {
                        LocalDate d = week.plusDays(i);
                        if (days.contains(d.getDayOfWeek()) && !d.isAfter(last)) {
                            emit.accept(d);
                        }
                    }
                }
            }
            case MONTHLY -> {
                int dayOfMonth = first.getDayOfMonth();
                LocalDate firstMonth = first.withDayOfMonth(1);
                long skip = Math.max(0, ChronoUnit.MONTHS.between(firstMonth, fromDate.withDayOfMonth(1)) / interval);
                for (LocalDate month = firstMonth.plusMonths(skip * interval); !month.isAfter(last);
                     month = month.plusMonths(interval)) {
                    if (dayOfMonth <= month.lengthOfMonth()) {
                        LocalDate d = month.withDayOfMonth(dayOfMonth);
                        if (!d.isAfter(last)) {
                            emit.accept(d);
                        }
                    }
                }
            }
        }
        return result;
    }

    /** candidate 가 이 반복의 (예외 적용 전) 회차 시작 시각인지. */
    public boolean isOccurrence(LocalDateTime seriesStart, LocalDate until, LocalDateTime candidate) {
        return !occurrences(seriesStart, until, candidate, candidate.plusNanos(1000)).isEmpty();
    }

    /** after 보다 엄격히 앞선 마지막 회차가 있는지 (반복을 자를 때 앞부분이 남는지 확인). */
    public boolean hasOccurrenceBefore(LocalDateTime seriesStart, LocalDate until, LocalDateTime before) {
        return !occurrences(seriesStart, until, seriesStart, before).isEmpty();
    }
}
