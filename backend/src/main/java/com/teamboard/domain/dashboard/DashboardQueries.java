package com.teamboard.domain.dashboard;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;

import com.teamboard.domain.document.DocumentCategory;
import com.teamboard.domain.task.Task;
import com.teamboard.domain.task.TaskStatus;

import jakarta.persistence.EntityManager;

/** 대시보드 집계용 읽기 전용 쿼리. 다른 기능의 리포지토리를 건드리지 않으려고 따로 둡니다. */
@Repository
class DashboardQueries {

    private final EntityManager em;

    DashboardQueries(EntityManager em) {
        this.em = em;
    }

    Map<TaskStatus, Long> countByStatus(Long projectId) {
        Map<TaskStatus, Long> result = new EnumMap<>(TaskStatus.class);
        for (TaskStatus s : TaskStatus.values()) {
            result.put(s, 0L);
        }
        em.createQuery("""
                select t.status, count(t) from Task t where t.projectId = :p group by t.status
                """, Object[].class)
                .setParameter("p", projectId)
                .getResultList()
                .forEach(r -> result.put((TaskStatus) r[0], (Long) r[1]));
        return result;
    }

    /** 끝나지 않은 작업 중 마감일이 [from, to] 인 것. */
    List<Task> openTasksDue(Long projectId, LocalDate from, LocalDate to, int limit) {
        return em.createQuery("""
                select t from Task t
                where t.projectId = :p and t.status <> com.teamboard.domain.task.TaskStatus.DONE
                  and t.dueDate is not null and t.dueDate <= :to
                  and t.dueDate >= :from
                order by t.dueDate asc, t.id asc
                """, Task.class)
                .setParameter("p", projectId)
                .setParameter("from", from)
                .setParameter("to", to)
                .setMaxResults(limit)
                .getResultList();
    }

    long countOpenTasksDue(Long projectId, LocalDate from, LocalDate to) {
        return em.createQuery("""
                select count(t) from Task t
                where t.projectId = :p and t.status <> com.teamboard.domain.task.TaskStatus.DONE
                  and t.dueDate is not null and t.dueDate <= :to
                  and t.dueDate >= :from
                """, Long.class)
                .setParameter("p", projectId)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();
    }

    /** 담당자별·상태별 작업 수: [userId, status, count] */
    List<Object[]> countByAssigneeAndStatus(Long projectId) {
        return em.createQuery("""
                select a.userId, t.status, count(t) from Task t join t.assignees a
                where t.projectId = :p group by a.userId, t.status
                """, Object[].class)
                .setParameter("p", projectId)
                .getResultList();
    }

    /** 담당자별 지연 작업 수: [userId, count] */
    List<Object[]> countOverdueByAssignee(Long projectId, LocalDate today) {
        return em.createQuery("""
                select a.userId, count(t) from Task t join t.assignees a
                where t.projectId = :p and t.status <> com.teamboard.domain.task.TaskStatus.DONE
                  and t.dueDate < :today
                group by a.userId
                """, Object[].class)
                .setParameter("p", projectId)
                .setParameter("today", today)
                .getResultList();
    }

    long countUnassignedOpen(Long projectId) {
        return em.createQuery("""
                select count(t) from Task t
                where t.projectId = :p and t.status <> com.teamboard.domain.task.TaskStatus.DONE
                  and t.assignees is empty
                """, Long.class)
                .setParameter("p", projectId)
                .getSingleResult();
    }

    record DocRow(Long id, String title, DocumentCategory category, Long lastEditorId, Long authorId,
            LocalDateTime updatedAt) {
    }

    /** 최근 고친 문서 (본문 수정 시각, 없으면 메타 수정 시각 기준). */
    List<DocRow> recentDocuments(Long projectId, int limit) {
        return em.createQuery("""
                select new com.teamboard.domain.dashboard.DashboardQueries$DocRow(
                    d.id, d.title, d.category, d.lastEditorId, d.authorId,
                    coalesce(d.contentUpdatedAt, d.updatedAt))
                from Document d
                where d.projectId = :p and d.deletedAt is null
                order by coalesce(d.contentUpdatedAt, d.updatedAt) desc, d.id desc
                """, DocRow.class)
                .setParameter("p", projectId)
                .setMaxResults(limit)
                .getResultList();
    }
}
