package com.teamboard.domain.task;

import java.util.Collection;
import java.util.Map;

import com.teamboard.domain.task.dto.AssigneeSummary;

/** 담당자 id → 이름·프로필 사진. 목록 응답에서 한 번에 조회합니다. */
public interface AssigneeDirectory {

    Map<Long, AssigneeSummary> find(Collection<Long> userIds);
}
