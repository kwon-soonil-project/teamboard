package com.teamboard.domain.task;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import com.teamboard.global.entity.BaseTimeEntity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 작업이자 일정. 시작일·마감일로 캘린더·간트에 표시합니다.
 * <p>
 * 동시 수정은 {@link Version} 낙관적 락으로 막습니다. 담당자 목록은 Task가 소유하는 컬렉션이라
 * 담당자만 바뀌어도 버전이 오릅니다.
 */
@Entity
@Table(name = "tasks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Task extends BaseTimeEntity {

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

    /** 붙은 라벨 id. Task가 소유하는 컬렉션이라 바뀌면 버전이 오릅니다. */
    @ElementCollection
    @CollectionTable(name = "task_labels", joinColumns = @JoinColumn(name = "task_id"))
    @Column(name = "label_id")
    private Set<Long> labelIds = new LinkedHashSet<>();

    /** 연결된 문서 id (기획서·설계서 등). */
    @ElementCollection
    @CollectionTable(name = "task_documents", joinColumns = @JoinColumn(name = "task_id"))
    @Column(name = "document_id")
    private Set<Long> documentIds = new LinkedHashSet<>();

    /** 선행 작업 id. 이 작업은 선행 작업이 끝난 뒤 시작합니다(간트 화살표). */
    @ElementCollection
    @CollectionTable(name = "task_dependencies", joinColumns = @JoinColumn(name = "task_id"))
    @Column(name = "predecessor_id")
    private Set<Long> predecessorIds = new LinkedHashSet<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "task_id", nullable = false, updatable = false)
    @OrderBy("id asc")
    private List<TaskAssignee> assignees = new ArrayList<>();


    public Task(Long projectId, Long parentId, String title, Long createdBy) {
        this.projectId = projectId;
        this.parentId = parentId;
        this.title = title;
        this.createdBy = createdBy;
    }

    public void changeTitle(String title) {
        this.title = title;
    }

    public void changeDescription(String description) {
        this.description = description;
    }

    public void changeMilestone(Long milestoneId) {
        this.milestoneId = milestoneId;
    }

    public void changeStatus(TaskStatus status) {
        this.status = status;
        if (status == TaskStatus.DONE) {
            this.progress = 100;
        }
    }

    public void changePriority(TaskPriority priority) {
        this.priority = priority;
    }

    public void changeSchedule(LocalDate startDate, LocalDate dueDate) {
        this.startDate = startDate;
        this.dueDate = dueDate;
    }

    public void changeProgress(int progress) {
        this.progress = progress;
    }

    public void changeSortOrder(double sortOrder) {
        this.sortOrder = sortOrder;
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
                assignees.add(new TaskAssignee(userId));
                added.add(userId);
            }
        }
        return added;
    }

    public void replaceLabels(Collection<Long> ids) {
        labelIds.retainAll(ids);
        labelIds.addAll(ids);
    }

    public void replaceDocuments(Collection<Long> ids) {
        documentIds.retainAll(ids);
        documentIds.addAll(ids);
    }

    public void replacePredecessors(Collection<Long> ids) {
        predecessorIds.retainAll(ids);
        predecessorIds.addAll(ids);
    }
}
