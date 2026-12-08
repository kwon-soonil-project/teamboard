package com.teamboard.domain.task;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 작업이자 일정. 시작일·마감일로 캘린더·간트에 표시합니다.
 * <p>
 * 동시 수정은 {@link Version} 낙관적 락으로 막습니다. 담당자만 바뀌어도 버전이 오르도록
 * 변경 메서드마다 {@link #touch()}로 updatedAt을 바꿉니다.
 */
@Entity
@Table(name = "tasks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long projectId;

    private Long milestoneId;

    /** 상위 작업. 하위 작업은 한 단계까지만 둡니다. */
    @Column(updatable = false)
    private Long parentId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskStatus status = TaskStatus.TODO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskPriority priority = TaskPriority.MEDIUM;

    private LocalDate startDate;

    private LocalDate dueDate;

    @Column(nullable = false)
    private int progress;

    @Column(nullable = false)
    private double sortOrder;

    @Column(nullable = false, updatable = false)
    private Long createdBy;

    @Version
    private Long version;

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id asc")
    private List<TaskAssignee> assignees = new ArrayList<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    public Task(Long projectId, Long parentId, String title, Long createdBy) {
        this.projectId = projectId;
        this.parentId = parentId;
        this.title = title;
        this.createdBy = createdBy;
    }

    @PrePersist
    @PreUpdate
    void fillUpdatedAt() {
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
    }

    /** 엔티티를 변경 상태로 만들어 버전을 올립니다. */
    private void touch() {
        this.updatedAt = Instant.now();
    }

    public void changeTitle(String title) {
        this.title = title;
        touch();
    }

    public void changeDescription(String description) {
        this.description = description;
        touch();
    }

    public void changeMilestone(Long milestoneId) {
        this.milestoneId = milestoneId;
        touch();
    }

    public void changeStatus(TaskStatus status) {
        this.status = status;
        if (status == TaskStatus.DONE) {
            this.progress = 100;
        }
        touch();
    }

    public void changePriority(TaskPriority priority) {
        this.priority = priority;
        touch();
    }

    public void changeSchedule(LocalDate startDate, LocalDate dueDate) {
        this.startDate = startDate;
        this.dueDate = dueDate;
        touch();
    }

    public void changeProgress(int progress) {
        this.progress = progress;
        touch();
    }

    public void changeSortOrder(double sortOrder) {
        this.sortOrder = sortOrder;
        touch();
    }

    public Set<Long> assigneeIds() {
        Set<Long> ids = new LinkedHashSet<>();
        assignees.forEach(a -> ids.add(a.getUserId()));
        return ids;
    }

    /** 담당자를 주어진 목록으로 바꾸고, 새로 배정된 사용자 id를 돌려줍니다. */
    public Set<Long> replaceAssignees(Collection<Long> userIds) {
        Set<Long> wanted = new LinkedHashSet<>(userIds);
        Set<Long> before = assigneeIds();
        assignees.removeIf(a -> !wanted.contains(a.getUserId()));
        Set<Long> added = new LinkedHashSet<>();
        for (Long userId : wanted) {
            if (!before.contains(userId)) {
                assignees.add(new TaskAssignee(this, userId));
                added.add(userId);
            }
        }
        if (!added.isEmpty() || before.size() != wanted.size()) {
            touch();
        }
        return added;
    }
}
