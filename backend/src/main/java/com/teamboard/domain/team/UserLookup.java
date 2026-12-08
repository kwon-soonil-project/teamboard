package com.teamboard.domain.team;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

import com.teamboard.domain.user.AccountType;

/** 팀·프로젝트 화면에 필요한 사용자 정보(이름·이메일)만 읽는 창구. */
public interface UserLookup {

    record UserSummary(Long id, String name, String email, AccountType accountType) {

        public boolean isAgent() {
            return accountType == AccountType.AGENT;
        }
    }

    Map<Long, UserSummary> findAll(Collection<Long> userIds);

    Optional<UserSummary> find(Long userId);

    /** 이메일은 대소문자를 구분하지 않습니다. */
    Optional<UserSummary> findByEmail(String email);
}
