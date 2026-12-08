package com.teamboard.domain.dashboard;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.teamboard.domain.document.DocumentCategory;
import com.teamboard.domain.meeting.dto.MeetingOccurrenceResponse;
import com.teamboard.domain.milestone.dto.MilestoneResponse;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.task.TaskPriority;
import com.teamboard.domain.task.TaskStatus;
import com.teamboard.domain.task.dto.AssigneeSummary;
import com.teamboard.domain.user.AccountType;

/**
 * 프로젝트 개요(대시보드) 한 화면에 필요한 값을 한 번에 담습니다.
 *
 * @param today     기준 날짜(요청한 사람의 로컬 날짜, 없으면 서버 날짜)
 * @param weekStart 이번 주 월요일
 * @param weekEnd   이번 주 일요일
 */
public record DashboardResponse(
        LocalDate today,
        LocalDate weekStart,
        LocalDate weekEnd,
        Progress progress,
        TaskList dueThisWeek,
        TaskList overdue,
        List<MemberWorkload> members,
        long unassignedOpenTasks,
        MilestoneResponse nextMilestone,
        List<RecentDocument> recentDocuments,
        List<MeetingOccurrenceResponse> upcomingMeetings) {

    /** 진척률: 완료 작업 수 / 전체 작업 수 (하위 작업 포함). */
    public record Progress(long total, long done, int percent, Map<TaskStatus, Long> byStatus) {
    }

    /** 앞에서 몇 개만 담은 작업 목록과 전체 개수. */
    public record TaskList(long total, List<TaskBrief> items) {
    }

    public record TaskBrief(Long id, String title, TaskStatus status, TaskPriority priority, LocalDate dueDate,
            List<AssigneeSummary> assignees) {
    }

    /** 멤버별 담당 작업 수. 작업이 없는 멤버도 0으로 담습니다. */
    public record MemberWorkload(Long userId, String name, AccountType accountType, ProjectRole role, long todo,
            long inProgress, long review, long done, long open, long overdue) {

        public static MemberWorkload of(Long userId, String name, AccountType accountType, ProjectRole role,
                long todo, long inProgress, long review, long done, long overdue) {
            return new MemberWorkload(userId, name, accountType, role, todo, inProgress, review, done,
                    todo + inProgress + review, overdue);
        }
    }

    public record RecentDocument(Long id, String title, DocumentCategory category, Long lastEditorId,
            String lastEditorName, LocalDateTime updatedAt) {
    }
}
