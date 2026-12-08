package com.teamboard.domain.meeting.support;

import java.time.LocalDateTime;
import java.util.Collection;

import com.teamboard.domain.meeting.Meeting;

/**
 * 회의 변경을 실시간 반영·알림 쪽에 알리는 자리. 모두 트랜잭션 안에서 부릅니다.
 * TODO(실시간·알림 PR 합친 뒤): ProjectEventPublisher.publish(...) 와
 * NotificationService.send(...) 를 부르는 구현으로 바꿉니다.
 * <ul>
 *   <li>실시간: MEETING_CREATED / MEETING_UPDATED / MEETING_DELETED / MEETING_RESPONSE_UPDATED</li>
 *   <li>알림: MEETING_INVITED(등록·새 참석자), MEETING_UPDATED(시간·장소 변경), MEETING_CANCELLED</li>
 * </ul>
 */
public interface MeetingNotifier {

    /** 회의 등록. 참석자 전원이 invited 입니다. */
    void created(Meeting meeting, long actorId);

    /**
     * 회의 내용 변경.
     *
     * @param occurrence      한 회차만 바꿨으면 그 회차의 원래 시작 시각, 아니면 null
     * @param invited         새로 초대된 사람 (MEETING_INVITED)
     * @param scheduleChanged 시간·장소가 바뀌었는지 (기존 참석자에게 MEETING_UPDATED)
     */
    void updated(Meeting meeting, LocalDateTime occurrence, Collection<Long> invited, boolean scheduleChanged,
                 long actorId);

    /**
     * "이후 회차 모두 변경"으로 반복을 나눔. 실시간은 original 은 MEETING_UPDATED, created 는 MEETING_CREATED.
     * 알림은 invited 에 MEETING_INVITED, scheduleChanged 면 나머지 참석자에게 MEETING_UPDATED.
     */
    void split(Meeting original, Meeting created, Collection<Long> invited, boolean scheduleChanged, long actorId);

    /**
     * 회의 또는 회차 취소·삭제. 참석자에게 MEETING_CANCELLED.
     *
     * @param occurrence 한 회차만 취소했으면 그 회차, "이후 모두"면 첫 취소 회차, 전체 삭제면 null
     * @param removed    meetings 행이 지워졌는지
     */
    void cancelled(Meeting meeting, LocalDateTime occurrence, Collection<Long> attendeeIds, boolean removed,
                   long actorId);

    /** 참석 응답 변경 (실시간 반영만). */
    void responded(Meeting meeting, long userId, long actorId);
}
