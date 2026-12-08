package com.teamboard.domain.meeting.support;

import java.util.Collection;
import java.util.Set;

/**
 * 회의 기능이 로그인·프로젝트 권한 기능에서 빌려 쓰는 부분.
 * 로그인(CurrentUser)과 프로젝트 권한(ProjectAccess) PR 이 합쳐지면 그 코드를 부르는 구현으로 바꿉니다.
 */
public interface MeetingAccess {

    /** 로그인한 사용자 id. 없으면 401. */
    long currentUserId();

    /**
     * 현재 사용자가 프로젝트에서 min 이상의 역할인지 확인하고 역할을 돌려줍니다.
     * 멤버가 아니면 404(프로젝트 존재를 숨김), 역할이 모자라면 403 을 던집니다.
     */
    MeetingRole require(long projectId, MeetingRole min);

    /** userIds 중 프로젝트 멤버가 아닌 사람 (참석자 검증용). */
    Set<Long> nonMembers(long projectId, Collection<Long> userIds);
}
