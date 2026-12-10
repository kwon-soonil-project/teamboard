package com.teamboard.domain.task.dto;

/** 작업에 연결된 문서(휴지통에 간 문서는 빠집니다). */
public record LinkedDocument(Long id, String title) {
}
