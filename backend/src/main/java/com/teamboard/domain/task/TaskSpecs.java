package com.teamboard.domain.task;

import java.time.LocalDate;

import org.springframework.data.jpa.domain.Specification;

import com.teamboard.domain.task.dto.TaskSearchCondition;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;

final class TaskSpecs {

    private TaskSpecs() {
    }

    static Specification<Task> search(Long projectId, TaskSearchCondition c) {
        return (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            predicates.add(cb.equal(root.get("projectId"), projectId));
            if (c.status() != null) {
                predicates.add(cb.equal(root.get("status"), c.status()));
            }
            if (c.milestoneId() != null) {
                predicates.add(cb.equal(root.get("milestoneId"), c.milestoneId()));
            }
            if (c.assigneeId() != null) {
                Join<Task, TaskAssignee> a = root.join("assignees");
                predicates.add(cb.equal(a.get("userId"), c.assigneeId()));
            }
            if (c.labelId() != null) {
                predicates.add(cb.equal(root.join("labelIds"), c.labelId()));
            }
            if (c.documentId() != null) {
                predicates.add(cb.equal(root.join("documentIds"), c.documentId()));
            }
            // 일정 기간 겹침: (시작 ?? 마감) <= to AND (마감 ?? 시작) >= from. 날짜가 하나도 없는 작업은 빠집니다.
            Expression<LocalDate> start = cb.coalesce(root.get("startDate"), root.get("dueDate"));
            Expression<LocalDate> end = cb.coalesce(root.get("dueDate"), root.get("startDate"));
            if (c.to() != null) {
                predicates.add(cb.lessThanOrEqualTo(start, c.to()));
            }
            if (c.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(end, c.from()));
            }
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }
}
