package com.teamboard.domain.task;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.teamboard.domain.task.dto.AssigneeSummary;
import com.teamboard.domain.user.UserRepository;

import lombok.RequiredArgsConstructor;

/** users 테이블에서 담당자 이름·프로필 사진을 한 번에 읽습니다. */
@Component
@RequiredArgsConstructor
class UserAssigneeDirectory implements AssigneeDirectory {

    private final UserRepository userRepository;

    @Override
    public Map<Long, AssigneeSummary> find(Collection<Long> userIds) {
        Map<Long, AssigneeSummary> result = new LinkedHashMap<>();
        userRepository.findAllById(userIds).forEach(u -> result.put(u.getId(),
                new AssigneeSummary(u.getId(), u.getName(), u.getProfileImageUrl())));
        return result;
    }
}
