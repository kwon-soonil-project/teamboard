package com.teamboard.domain.task;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    Optional<Task> findByIdAndProjectId(Long id, Long projectId);

    List<Task> findAllByParentId(Long parentId);

    @Query("select coalesce(max(t.sortOrder), 0) from Task t where t.projectId = :projectId")
    double maxSortOrder(@Param("projectId") Long projectId);

    /** 마일스톤 삭제 시 소속 작업을 떼어 내고 버전을 올립니다(열려 있는 화면의 수정이 409가 되도록). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Task t set t.milestoneId = null, t.version = t.version + 1 where t.milestoneId = :milestoneId")
    int detachMilestone(@Param("milestoneId") Long milestoneId);

    /** 마감 하루 전 알림용: 그 날 마감인 끝나지 않은 작업 (담당자 함께) */
    @Query("""
            select distinct t from Task t left join fetch t.assignees
            where t.dueDate = :date and t.status <> com.teamboard.domain.task.TaskStatus.DONE
            """)
    List<Task> findOpenDueOn(@Param("date") java.time.LocalDate date);

    @Query("""
            select t from Task t join t.assignees a
            where a.userId = :userId and t.status <> com.teamboard.domain.task.TaskStatus.DONE
            order by t.dueDate asc nulls last, t.id asc
            """)
    List<Task> findOpenTasksAssignedTo(@Param("userId") Long userId);

    @Query("""
            select t.milestoneId as milestoneId, count(t) as total,
                   sum(case when t.status = com.teamboard.domain.task.TaskStatus.DONE then 1 else 0 end) as done
            from Task t
            where t.projectId = :projectId and t.milestoneId in :milestoneIds
            group by t.milestoneId
            """)
    List<MilestoneTaskCount> countByMilestones(@Param("projectId") Long projectId,
            @Param("milestoneIds") Collection<Long> milestoneIds);

    /** 프로젝트 안 선후 관계 전체 (순환 검사용). */
    @Query("select t.id as taskId, p as predecessorId from Task t join t.predecessorIds p where t.projectId = :projectId")
    List<DependencyEdge> findDependencyEdges(@Param("projectId") Long projectId);

    interface DependencyEdge {
        Long getTaskId();

        Long getPredecessorId();
    }

    interface MilestoneTaskCount {
        Long getMilestoneId();

        long getTotal();

        long getDone();
    }
}
