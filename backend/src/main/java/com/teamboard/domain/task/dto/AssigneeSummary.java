package com.teamboard.domain.task.dto;

/** 작업 카드에 바로 보여 줄 담당자 정보. */
public record AssigneeSummary(Long userId, String name, String profileImageUrl) {
}
