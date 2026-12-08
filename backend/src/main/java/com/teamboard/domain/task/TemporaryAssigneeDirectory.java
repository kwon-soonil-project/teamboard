package com.teamboard.domain.task;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.teamboard.domain.task.dto.AssigneeSummary;

/**
 * [임시] 로그인 PR(users 테이블)이 합쳐지면 UserRepository.findAllById로 이름을 채우는 구현으로 바꿉니다.
 * 그 전까지는 이름 없이 id만 돌려줍니다.
 */
@Component
class TemporaryAssigneeDirectory implements AssigneeDirectory {

    @Override
    public Map<Long, AssigneeSummary> find(Collection<Long> userIds) {
        Map<Long, AssigneeSummary> result = new LinkedHashMap<>();
        userIds.forEach(id -> result.put(id, new AssigneeSummary(id, null, null)));
        return result;
    }
}
