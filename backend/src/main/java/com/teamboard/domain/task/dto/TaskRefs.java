package com.teamboard.domain.task.dto;

import java.util.Map;

import com.teamboard.domain.label.LabelDto;

/** 응답을 만들 때 한 번에 불러온 담당자·라벨·문서 정보. */
public record TaskRefs(Map<Long, AssigneeSummary> users, Map<Long, LabelDto.Response> labels,
        Map<Long, LinkedDocument> documents) {
}
