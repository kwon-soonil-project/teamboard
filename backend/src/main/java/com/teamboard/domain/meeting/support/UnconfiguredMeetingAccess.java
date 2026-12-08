package com.teamboard.domain.meeting.support;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 임시 구현: 프로젝트 권한 기능이 아직 없으므로 모든 프로젝트 접근을 막습니다(404).
 * TODO(팀·프로젝트 PR 합친 뒤): ProjectAccess.require / findRole, CurrentUser.id() 를 부르도록 바꿉니다.
 */
@Component
public class UnconfiguredMeetingAccess implements MeetingAccess {

    @Override
    public long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new MeetingApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "로그인이 필요해요.");
        }
        try {
            return Long.parseLong(auth.getName());
        } catch (NumberFormatException e) {
            throw new MeetingApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "로그인이 필요해요.");
        }
    }

    @Override
    public MeetingRole require(long projectId, MeetingRole min) {
        throw new MeetingApiException(HttpStatus.NOT_FOUND, "PROJECT_NOT_FOUND", "프로젝트를 찾을 수 없어요.");
    }

    @Override
    public Set<Long> nonMembers(long projectId, Collection<Long> userIds) {
        return new HashSet<>(userIds);
    }
}
