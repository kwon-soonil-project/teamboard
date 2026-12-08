package com.teamboard.domain.dashboard;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.dashboard.DashboardResponse.MemberWorkload;
import com.teamboard.domain.dashboard.DashboardResponse.Progress;
import com.teamboard.domain.dashboard.DashboardResponse.RecentDocument;
import com.teamboard.domain.dashboard.DashboardResponse.TaskBrief;
import com.teamboard.domain.dashboard.DashboardResponse.TaskList;
import com.teamboard.domain.meeting.MeetingService;
import com.teamboard.domain.meeting.dto.MeetingOccurrenceResponse;
import com.teamboard.domain.milestone.MilestoneService;
import com.teamboard.domain.milestone.MilestoneStatus;
import com.teamboard.domain.milestone.dto.MilestoneResponse;
import com.teamboard.domain.project.ProjectMember;
import com.teamboard.domain.project.ProjectMemberRepository;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.permission.ProjectAccess;
import com.teamboard.domain.task.AssigneeDirectory;
import com.teamboard.domain.task.Task;
import com.teamboard.domain.task.TaskStatus;
import com.teamboard.domain.task.dto.AssigneeSummary;
import com.teamboard.domain.team.UserLookup;
import com.teamboard.domain.team.UserLookup.UserSummary;

/** 프로젝트 개요 화면의 집계. 모두 읽기 전용이고 VIEWER 이상이면 볼 수 있습니다. */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    /** 목록 칸마다 보여 줄 최대 개수 */
    static final int LIST_LIMIT = 5;
    /** 다가오는 회의를 찾는 기간 */
    static final int MEETING_DAYS = 14;
    private static final LocalDate MIN_DATE = LocalDate.of(1970, 1, 1);

    private final ProjectAccess projectAccess;
    private final DashboardQueries queries;
    private final ProjectMemberRepository memberRepository;
    private final UserLookup userLookup;
    private final AssigneeDirectory assigneeDirectory;
    private final MilestoneService milestoneService;
    private final MeetingService meetingService;
    private final Clock clock;

    public DashboardService(ProjectAccess projectAccess, DashboardQueries queries,
            ProjectMemberRepository memberRepository, UserLookup userLookup, AssigneeDirectory assigneeDirectory,
            MilestoneService milestoneService, MeetingService meetingService, ObjectProvider<Clock> clock) {
        this.projectAccess = projectAccess;
        this.queries = queries;
        this.memberRepository = memberRepository;
        this.userLookup = userLookup;
        this.assigneeDirectory = assigneeDirectory;
        this.milestoneService = milestoneService;
        this.meetingService = meetingService;
        this.clock = clock.getIfAvailable(Clock::systemDefaultZone);
    }

    /**
     * @param date 요청한 사람의 오늘 날짜(브라우저 로컬). 없으면 서버 날짜. 이번 주·지연 판단의 기준입니다.
     */
    public DashboardResponse get(Long projectId, Long userId, LocalDate date) {
        projectAccess.require(projectId, userId, ProjectRole.VIEWER);
        LocalDate today = date != null ? date : LocalDate.now(clock);
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);

        Map<TaskStatus, Long> byStatus = queries.countByStatus(projectId);
        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();
        long done = byStatus.get(TaskStatus.DONE);
        Progress progress = new Progress(total, done, total == 0 ? 0 : (int) Math.round(done * 100.0 / total),
                byStatus);

        List<Task> dueTasks = queries.openTasksDue(projectId, today, weekEnd, LIST_LIMIT);
        List<Task> overdueTasks = queries.openTasksDue(projectId, MIN_DATE, today.minusDays(1), LIST_LIMIT);
        Map<Long, AssigneeSummary> directory = assigneeDirectory.find(assigneeIds(dueTasks, overdueTasks));
        TaskList dueThisWeek = new TaskList(queries.countOpenTasksDue(projectId, today, weekEnd),
                briefs(dueTasks, directory));
        TaskList overdue = new TaskList(queries.countOpenTasksDue(projectId, MIN_DATE, today.minusDays(1)),
                briefs(overdueTasks, directory));

        List<ProjectMember> members = memberRepository.findAllByProjectIdOrderById(projectId);
        Set<Long> userIds = new HashSet<>();
        members.forEach(m -> userIds.add(m.getUserId()));
        List<DocWithEditor> docs = recentDocs(projectId, userIds);
        Map<Long, UserSummary> users = userLookup.findAll(userIds);

        return new DashboardResponse(today, weekStart, weekEnd, progress, dueThisWeek, overdue,
                workloads(projectId, today, members, users), queries.countUnassignedOpen(projectId),
                nextMilestone(projectId, userId, today), recentDocuments(docs, users),
                upcomingMeetings(projectId));
    }

    private static Collection<Long> assigneeIds(List<Task> a, List<Task> b) {
        Set<Long> ids = new LinkedHashSet<>();
        a.forEach(t -> ids.addAll(t.assigneeIds()));
        b.forEach(t -> ids.addAll(t.assigneeIds()));
        return ids;
    }

    private static List<TaskBrief> briefs(List<Task> tasks, Map<Long, AssigneeSummary> directory) {
        return tasks.stream()
                .map(t -> new TaskBrief(t.getId(), t.getTitle(), t.getStatus(), t.getPriority(), t.getDueDate(),
                        t.assigneeIds().stream()
                                .map(id -> directory.getOrDefault(id, new AssigneeSummary(id, null, null)))
                                .toList()))
                .toList();
    }

    private List<MemberWorkload> workloads(Long projectId, LocalDate today, List<ProjectMember> members,
            Map<Long, UserSummary> users) {
        Map<Long, Map<TaskStatus, Long>> counts = new HashMap<>();
        for (Object[] row : queries.countByAssigneeAndStatus(projectId)) {
            counts.computeIfAbsent((Long) row[0], k -> new HashMap<>()).put((TaskStatus) row[1], (Long) row[2]);
        }
        Map<Long, Long> overdue = new HashMap<>();
        for (Object[] row : queries.countOverdueByAssignee(projectId, today)) {
            overdue.put((Long) row[0], (Long) row[1]);
        }
        return members.stream().map(m -> {
            Map<TaskStatus, Long> c = counts.getOrDefault(m.getUserId(), Map.of());
            UserSummary u = users.get(m.getUserId());
            return MemberWorkload.of(m.getUserId(), u == null ? null : u.name(), u == null ? null : u.accountType(),
                    m.getRole(), c.getOrDefault(TaskStatus.TODO, 0L), c.getOrDefault(TaskStatus.IN_PROGRESS, 0L),
                    c.getOrDefault(TaskStatus.REVIEW, 0L), c.getOrDefault(TaskStatus.DONE, 0L),
                    overdue.getOrDefault(m.getUserId(), 0L));
        }).toList();
    }

    private MilestoneResponse nextMilestone(Long projectId, Long userId, LocalDate today) {
        return milestoneService.list(projectId, userId).stream()
                .filter(m -> m.status() == MilestoneStatus.OPEN && m.dueDate() != null && !m.dueDate().isBefore(today))
                .min(Comparator.comparing(MilestoneResponse::dueDate))
                .orElse(null);
    }

    private record DocWithEditor(DashboardQueries.DocRow row, Long editorId) {
    }

    private List<DocWithEditor> recentDocs(Long projectId, Set<Long> userIds) {
        return queries.recentDocuments(projectId, LIST_LIMIT).stream().map(d -> {
            Long editor = d.lastEditorId() != null ? d.lastEditorId() : d.authorId();
            if (editor != null) {
                userIds.add(editor);
            }
            return new DocWithEditor(d, editor);
        }).toList();
    }

    private static List<RecentDocument> recentDocuments(List<DocWithEditor> docs, Map<Long, UserSummary> users) {
        return docs.stream().map(d -> {
            UserSummary u = d.editorId() == null ? null : users.get(d.editorId());
            return new RecentDocument(d.row().id(), d.row().title(), d.row().category(), d.editorId(),
                    u == null ? null : u.name(), d.row().updatedAt());
        }).toList();
    }

    private List<MeetingOccurrenceResponse> upcomingMeetings(Long projectId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return meetingService.list(projectId, now, now.plusDays(MEETING_DAYS)).stream()
                .limit(LIST_LIMIT)
                .toList();
    }
}
