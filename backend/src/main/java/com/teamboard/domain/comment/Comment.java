package com.teamboard.domain.comment;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

import com.teamboard.global.entity.BaseTimeEntity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 문서·작업에 붙는 댓글 하나. parentId 가 있으면 답글(한 단계만). */
@Entity
@Table(name = "comments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Comment extends BaseTimeEntity {

    public static final int MAX_LENGTH = 5000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false, updatable = false)
    private Long projectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20, updatable = false)
    private CommentTargetType targetType;

    @Column(name = "target_id", nullable = false, updatable = false)
    private Long targetId;

    @Column(name = "parent_id", updatable = false)
    private Long parentId;

    @Column(name = "author_id", nullable = false, updatable = false)
    private Long authorId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "edited_at")
    private LocalDateTime editedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @ElementCollection
    @CollectionTable(name = "comment_mentions", joinColumns = @JoinColumn(name = "comment_id"))
    @Column(name = "user_id")
    private Set<Long> mentionIds = new LinkedHashSet<>();

    public Comment(Long projectId, CommentTargetType targetType, Long targetId, Long parentId, Long authorId,
            String content) {
        this.projectId = projectId;
        this.targetType = targetType;
        this.targetId = targetId;
        this.parentId = parentId;
        this.authorId = authorId;
        this.content = content;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public boolean isReply() {
        return parentId != null;
    }

    public void edit(String content, LocalDateTime now) {
        if (!content.equals(this.content)) {
            this.content = content;
            this.editedAt = now;
        }
    }

    /** 멘션을 바꾸고 새로 추가된 사람만 돌려줍니다. */
    public Set<Long> replaceMentions(Set<Long> ids) {
        Set<Long> added = new LinkedHashSet<>(ids);
        added.removeAll(mentionIds);
        mentionIds.retainAll(ids);
        mentionIds.addAll(ids);
        return added;
    }

    public void delete(LocalDateTime now) {
        this.deletedAt = now;
    }
}
