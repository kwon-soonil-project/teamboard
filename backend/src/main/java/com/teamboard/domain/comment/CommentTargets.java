package com.teamboard.domain.comment;

import java.util.LinkedHashSet;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.teamboard.domain.document.Document;
import com.teamboard.domain.document.DocumentRepository;
import com.teamboard.domain.task.Task;
import com.teamboard.domain.task.TaskRepository;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 댓글 대상(문서·작업)이 프로젝트 안에 있는지 확인하고, 알림에 쓸 제목과 관련자를 찾습니다. */
@Component
@RequiredArgsConstructor
class CommentTargets {

    private final DocumentRepository documentRepository;
    private final TaskRepository taskRepository;

    /**
     * @param title     알림 문장에 넣을 대상 제목
     * @param followers 새 댓글 알림을 받을 사람(문서 작성자, 작업 만든 사람·담당자)
     */
    record Target(CommentTargetType type, Long id, String title, Set<Long> followers) {
    }

    Target require(Long projectId, CommentTargetType type, Long targetId) {
        if (type == null || targetId == null) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "댓글 대상(targetType, targetId)을 알려 주세요.");
        }
        return switch (type) {
            case DOCUMENT -> {
                Document d = documentRepository.findByIdAndProjectIdAndDeletedAtIsNull(targetId, projectId)
                        .orElseThrow(() -> new ApiException(ErrorCode.DOCUMENT_NOT_FOUND));
                Set<Long> followers = new LinkedHashSet<>();
                followers.add(d.getAuthorId());
                yield new Target(type, targetId, d.getTitle(), followers);
            }
            case TASK -> {
                Task t = taskRepository.findByIdAndProjectId(targetId, projectId)
                        .orElseThrow(() -> new ApiException(ErrorCode.TASK_NOT_FOUND));
                Set<Long> followers = new LinkedHashSet<>();
                followers.add(t.getCreatedBy());
                followers.addAll(t.assigneeIds());
                yield new Target(type, targetId, t.getTitle(), followers);
            }
        };
    }
}
