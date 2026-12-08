package com.teamboard.domain.comment;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.activity.ActivityAction;
import com.teamboard.domain.activity.ActivityLogService;
import com.teamboard.domain.comment.CommentTargets.Target;
import com.teamboard.domain.comment.dto.CommentDtos.CommentDeleted;
import com.teamboard.domain.comment.dto.CommentDtos.CommentResponse;
import com.teamboard.domain.comment.dto.CommentDtos.CreateRequest;
import com.teamboard.domain.comment.dto.CommentDtos.UpdateRequest;
import com.teamboard.domain.comment.dto.CommentDtos.UserRef;
import com.teamboard.domain.notification.NotificationRequest;
import com.teamboard.domain.notification.NotificationService;
import com.teamboard.domain.notification.NotificationType;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.domain.user.UserRepository;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;
import com.teamboard.global.realtime.ProjectEventPublisher;
import com.teamboard.global.realtime.ProjectEventTypes;

import lombok.RequiredArgsConstructor;

/**
 * 문서·작업 댓글과 답글, @멘션.
 * <p>
 * 권한: 읽기·쓰기 VIEWER 이상(뷰어도 댓글 가능). 고치기는 작성자만. 삭제는 작성자 본인 또는 MANAGER.
 * 멘션된 사람에게 MENTION, 대상 관련자(문서 작성자·작업 만든 사람·담당자)와 답글의 원 댓글 작성자에게 COMMENT_ADDED 알림.
 * 변경은 COMMENT_CREATED/UPDATED/DELETED 실시간 이벤트로 알립니다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentService {

    private static final int SNIPPET_LENGTH = 80;

    private final CommentRepository commentRepository;
    private final CommentTargets targets;
    private final ProjectAccess projectAccess;
    private final UserRepository userRepository;
    private final ProjectEventPublisher eventPublisher;
    private final NotificationService notificationService;
    private final ActivityLogService activityLog;

    /** 대상의 댓글을 최상위 댓글 오래된 순, 각 답글을 replies 에 담아 돌려줍니다. */
    public List<CommentResponse> list(Long projectId, Long userId, CommentTargetType type, Long targetId) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        targets.require(projectId, type, targetId);
        List<Comment> all = commentRepository.findByProjectIdAndTargetTypeAndTargetIdOrderByIdAsc(projectId, type,
                targetId);

        Map<Long, List<Comment>> repliesByParent = new LinkedHashMap<>();
        for (Comment c : all) {
            if (c.isReply() && !c.isDeleted()) {
                repliesByParent.computeIfAbsent(c.getParentId(), k -> new ArrayList<>()).add(c);
            }
        }
        // 지운 댓글은 살아 있는 답글이 있을 때만 "삭제된 댓글" 자리로 남깁니다.
        List<Comment> roots = all.stream()
                .filter(c -> !c.isReply())
                .filter(c -> !c.isDeleted() || repliesByParent.containsKey(c.getId()))
                .toList();

        Set<Long> userIds = new LinkedHashSet<>();
        for (Comment c : all) {
            userIds.add(c.getAuthorId());
            userIds.addAll(c.getMentionIds());
        }
        Map<Long, UserRef> users = users(userIds);
        return roots.stream()
                .map(r -> CommentResponse.of(r, users, repliesByParent.getOrDefault(r.getId(), List.of()).stream()
                        .map(reply -> CommentResponse.of(reply, users, List.of()))
                        .toList()))
                .toList();
    }

    /** 대상 종류별 댓글 수 {targetId: count}. 작업 카드·문서 목록의 말풍선 숫자용. */
    public Map<Long, Long> counts(Long projectId, Long userId, CommentTargetType type) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        Map<Long, Long> result = new LinkedHashMap<>();
        for (Object[] row : commentRepository.countByTarget(projectId, type)) {
            result.put((Long) row[0], (Long) row[1]);
        }
        return result;
    }

    @Transactional
    public CommentResponse create(Long projectId, Long userId, CreateRequest req) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        Target target = targets.require(projectId, req.targetType(), req.targetId());

        Comment parent = null;
        if (req.parentId() != null) {
            parent = commentRepository.findByIdAndProjectId(req.parentId(), projectId)
                    .filter(p -> p.getTargetType() == target.type() && p.getTargetId().equals(target.id()))
                    .orElseThrow(() -> invalid("parentId", "답글을 달 댓글을 찾을 수 없습니다."));
            if (parent.isReply()) {
                Long rootId = parent.getParentId();
                parent = commentRepository.findById(rootId)
                        .orElseThrow(() -> invalid("parentId", "답글을 달 댓글을 찾을 수 없습니다."));
            }
            if (parent.isDeleted()) {
                throw invalid("parentId", "삭제된 댓글에는 답글을 달 수 없습니다.");
            }
        }

        Comment comment = new Comment(projectId, target.type(), target.id(), parent == null ? null : parent.getId(),
                userId, req.content().strip());
        Set<Long> mentioned = comment.replaceMentions(checkMentions(projectId, req.mentionIds()));
        commentRepository.saveAndFlush(comment);

        CommentResponse res = toResponse(comment);
        eventPublisher.publish(projectId, ProjectEventTypes.COMMENT_CREATED, comment.getId(), null, userId, res);
        activityLog.record(projectId, userId, target.type() == CommentTargetType.TASK
                ? ActivityAction.TASK_COMMENTED : ActivityAction.DOCUMENT_COMMENTED, target.id(), target.title(), null);

        String actor = name(res.author());
        notifyMentioned(comment, target, mentioned, actor, userId);
        Set<Long> followers = new LinkedHashSet<>(target.followers());
        if (parent != null) {
            followers.add(parent.getAuthorId());
        }
        followers.removeAll(mentioned);
        followers.remove(userId);
        // 대상에서 빠진 사람(멤버가 아닌 사람)에게는 보내지 않습니다.
        followers.removeIf(id -> projectAccess.findRole(projectId, id).isEmpty());
        String what = parent != null ? "답글을" : "댓글을";
        notificationService.send(new NotificationRequest(followers, NotificationType.COMMENT_ADDED, projectId,
                target.type().name(), target.id(),
                actor + "님이 '" + target.title() + "' " + target.type().label() + "에 " + what + " 남겼습니다: "
                        + snippet(comment.getContent()),
                userId));
        return res;
    }

    @Transactional
    public CommentResponse update(Long projectId, Long userId, Long commentId, UpdateRequest req) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        Comment comment = load(projectId, commentId);
        if (!comment.getAuthorId().equals(userId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "본인이 쓴 댓글만 고칠 수 있습니다.");
        }
        Target target = targets.require(projectId, comment.getTargetType(), comment.getTargetId());
        comment.edit(req.content().strip(), LocalDateTime.now());
        Set<Long> mentioned = req.mentionIds() == null ? Set.of()
                : comment.replaceMentions(checkMentions(projectId, req.mentionIds()));
        commentRepository.saveAndFlush(comment);

        CommentResponse res = toResponse(comment);
        eventPublisher.publish(projectId, ProjectEventTypes.COMMENT_UPDATED, comment.getId(), null, userId, res);
        notifyMentioned(comment, target, mentioned, name(res.author()), userId);
        return res;
    }

    @Transactional
    public void delete(Long projectId, Long userId, Long commentId) {
        ProjectRole role = projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        Comment comment = load(projectId, commentId);
        if (role != ProjectRole.MANAGER && !comment.getAuthorId().equals(userId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "본인이 쓴 댓글만 삭제할 수 있습니다.");
        }
        comment.delete(LocalDateTime.now());
        commentRepository.saveAndFlush(comment);
        eventPublisher.publish(projectId, ProjectEventTypes.COMMENT_DELETED, comment.getId(), null, userId,
                new CommentDeleted(comment.getId(), comment.getTargetType(), comment.getTargetId(),
                        comment.getParentId()));
    }

    private void notifyMentioned(Comment comment, Target target, Set<Long> mentioned, String actor, Long actorId) {
        if (mentioned.isEmpty()) {
            return;
        }
        notificationService.send(new NotificationRequest(mentioned, NotificationType.MENTION, comment.getProjectId(),
                target.type().name(), target.id(),
                actor + "님이 '" + target.title() + "' " + target.type().label() + " 댓글에서 회원님을 언급했습니다: "
                        + snippet(comment.getContent()),
                actorId));
    }

    private Set<Long> checkMentions(Long projectId, Collection<Long> ids) {
        Set<Long> result = new LinkedHashSet<>();
        if (ids == null) {
            return result;
        }
        for (Long id : ids) {
            if (id == null || projectAccess.findRole(projectId, id).isEmpty()) {
                throw invalid("mentionIds", "프로젝트 멤버만 멘션할 수 있습니다.");
            }
            result.add(id);
        }
        return result;
    }

    private CommentResponse toResponse(Comment c) {
        Set<Long> ids = new LinkedHashSet<>();
        ids.add(c.getAuthorId());
        ids.addAll(c.getMentionIds());
        return CommentResponse.of(c, users(ids), List.of());
    }

    private Map<Long, UserRef> users(Collection<Long> ids) {
        Map<Long, UserRef> result = new LinkedHashMap<>();
        userRepository.findAllById(ids).forEach(u -> result.put(u.getId(),
                new UserRef(u.getId(), u.getName(), u.getProfileImageUrl(), u.getAccountType().name())));
        return result;
    }

    private Comment load(Long projectId, Long commentId) {
        return commentRepository.findByIdAndProjectId(commentId, projectId)
                .filter(c -> !c.isDeleted())
                .orElseThrow(() -> new ApiException(ErrorCode.COMMENT_NOT_FOUND));
    }

    private static String name(UserRef ref) {
        return ref.name() != null ? ref.name() : "누군가";
    }

    private static String snippet(String content) {
        String flat = content.replaceAll("\\s+", " ").strip();
        return flat.length() <= SNIPPET_LENGTH ? flat : flat.substring(0, SNIPPET_LENGTH - 1) + "…";
    }

    private static ApiException invalid(String field, String message) {
        return new ApiException(ErrorCode.INVALID_INPUT, message, Map.of("field", field));
    }
}
