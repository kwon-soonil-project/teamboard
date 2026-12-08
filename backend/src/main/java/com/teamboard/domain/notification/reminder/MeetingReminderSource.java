package com.teamboard.domain.notification.reminder;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 회의 시작 30분 전 알림에 쓸 회의 회차를 알려 주는 쪽. 회의 기능이 이 인터페이스를 구현한 빈을 하나 등록합니다.
 * 빈이 없으면 리마인더 스케줄러는 아무것도 하지 않습니다.
 */
public interface MeetingReminderSource {

    /**
     * 시작 시각이 {@code (fromExclusive, toInclusive]} 안에 있는 회차.
     * 반복 회의는 기간 안 회차를 펼치고, 취소된 회차와 참석을 거절한 사람은 빼 주세요.
     * 시간은 서버 시간대(Asia/Seoul) 기준입니다.
     */
    List<UpcomingMeeting> findStartingBetween(LocalDateTime fromExclusive, LocalDateTime toInclusive);
}
