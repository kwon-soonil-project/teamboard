package com.teamboard.domain.comment.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.teamboard.domain.comment.Comment;
import com.teamboard.domain.comment.CommentTargetType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class CommentDtos {

    private CommentDtos() {
    }

    /**
     * 댓글 쓰기. 답글은 parentId(최상위 댓글 id, 답글의 id를 주면 그 답글의 최상위 댓글에 붙습니다).
     * mentionIds 는 본문에서 @로 부른 프로젝트 멤버 id.
     */
    public record CreateRequest(
            @NotNull CommentTargetType targetType,
            @NotNull Long targetId,
            Long parentId,
            @NotBlank @Size(max = Comment.MAX_LENGTH) String content,
            List<Long> mentionIds) {
    }

    /** 댓글 고치기(작성자만). mentionIds 를 빼면 멘션은 그대로 둡니다. */
    public record UpdateRequest(
            @NotBlank @Size(max = Comment.MAX_LENGTH) String content,
            List<Long> mentionIds) {
    }

    /** 작성자·멘션 대상 표시용. accountType 이 AGENT 면 화면에 AI 배지. */
    public record UserRef(Long userId, String name, String profileImageUrl, String accountType) {
    }

    /**
     * 댓글 하나. 삭제됐지만 답글이 남아 있는 댓글은 deleted=true, content=null 로 옵니다.
     * 최상위 댓글은 replies 에 답글을 오래된 순으로 담습니다(답글의 replies 는 빈 목록).
     */
    public record CommentResponse(
            Long id,
            Long projectId,
            CommentTargetType targetType,
            Long targetId,
            Long parentId,
            UserRef author,
            String content,
            List<UserRef> mentions,
            boolean edited,
            boolean deleted,
            LocalDateTime createdAt,
            LocalDateTime editedAt,
            List<CommentResponse> replies) {

        public static CommentResponse of(Comment c, Map<Long, UserRef> users, List<CommentResponse> replies) {
            boolean deleted = c.isDeleted();
            return new CommentResponse(c.getId(), c.getProjectId(), c.getTargetType(), c.getTargetId(),
                    c.getParentId(), user(users, c.getAuthorId()), deleted ? null : c.getContent(),
                    deleted ? List.of() : c.getMentionIds().stream().map(id -> user(users, id)).toList(),
                    c.getEditedAt() != null, deleted, c.getCreatedAt(), c.getEditedAt(), replies);
        }

        private static UserRef user(Map<Long, UserRef> users, Long id) {
            UserRef ref = users.get(id);
            return ref != null ? ref : new UserRef(id, null, null, null);
        }
    }

    /** 실시간 COMMENT_DELETED 페이로드. */
    public record CommentDeleted(Long id, CommentTargetType targetType, Long targetId, Long parentId) {
    }
}
