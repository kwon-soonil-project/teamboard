package com.teamboard.global.realtime;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import com.teamboard.domain.notification.NotificationRequest;
import com.teamboard.domain.notification.NotificationService;
import com.teamboard.domain.notification.NotificationType;
import com.teamboard.domain.project.Project;
import com.teamboard.domain.project.ProjectRepository;
import com.teamboard.domain.project.ProjectRole;
import com.teamboard.domain.project.event.ProjectMemberChangedEvent;
import com.teamboard.global.realtime.presence.PresenceController;
import com.teamboard.global.realtime.presence.PresenceRegistry;

/**
 * 프로젝트 멤버 추가·역할 변경·제외를 실시간으로 반영합니다.
 * <ul>
 *   <li>프로젝트 화면을 보는 사람들에게 MEMBER_CHANGED / MEMBER_REMOVED 이벤트 (payload: userId, role)</li>
 *   <li>당사자에게 ROLE_CHANGED / PROJECT_REMOVED 알림 (본인이 한 변경이면 알림 없음)</li>
 *   <li>빠진 사람은 접속자 목록에서 빼고, 그 프로젝트 토픽 구독도 서버에서 끊습니다</li>
 * </ul>
 */
@Component
class ProjectMemberRealtimeListener {

    private static final Map<ProjectRole, String> ROLE_LABEL = Map.of(
            ProjectRole.MANAGER, "관리자", ProjectRole.EDITOR, "편집자", ProjectRole.VIEWER, "뷰어");

    private final ProjectEventPublisher projectEvents;
    private final NotificationService notifications;
    private final ProjectRepository projects;
    private final PresenceRegistry presence;
    private final PresenceController presenceController;
    private final RealtimeSubscriptions subscriptions;
    private final TransactionTemplate newTransaction;

    ProjectMemberRealtimeListener(ProjectEventPublisher projectEvents, NotificationService notifications,
            ProjectRepository projects, PresenceRegistry presence, PresenceController presenceController,
            RealtimeSubscriptions subscriptions, PlatformTransactionManager transactionManager) {
        this.projectEvents = projectEvents;
        this.notifications = notifications;
        this.projects = projects;
        this.presence = presence;
        this.presenceController = presenceController;
        this.subscriptions = subscriptions;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onMemberChanged(ProjectMemberChangedEvent event) {
        // 원래 트랜잭션은 끝났으므로 알림 저장은 새 트랜잭션에서. 그 커밋 뒤 이벤트·알림이 전송됩니다.
        newTransaction.executeWithoutResult(status -> notifyChange(event));
        if (event.removed()) {
            // 빠진 사람에게도 MEMBER_REMOVED 가 닿은 뒤 구독을 끊습니다.
            subscriptions.unsubscribeFromProject(event.userId(), event.projectId());
            if (presence.removeUser(event.projectId(), event.userId())) {
                presenceController.broadcast(event.projectId());
            }
        }
    }

    private void notifyChange(ProjectMemberChangedEvent event) {
        Long projectId = event.projectId();
        String projectName = projects.findById(projectId).map(Project::getName).orElse(null);
        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", event.userId());
        payload.put("role", event.newRole());

        if (event.removed()) {
            projectEvents.publish(projectId, ProjectEventTypes.MEMBER_REMOVED, event.userId(), null,
                    event.actorId(), payload);
            notifications.send(new NotificationRequest(List.of(event.userId()), NotificationType.PROJECT_REMOVED,
                    projectId, "PROJECT", projectId,
                    projectName == null
                            ? "프로젝트가 삭제되어 더 이상 볼 수 없습니다."
                            : "'%s' 프로젝트에서 제외되었습니다.".formatted(projectName),
                    event.actorId()));
        } else {
            projectEvents.publish(projectId, ProjectEventTypes.MEMBER_CHANGED, event.userId(), null,
                    event.actorId(), payload);
            notifications.send(new NotificationRequest(List.of(event.userId()), NotificationType.ROLE_CHANGED,
                    projectId, "PROJECT", projectId,
                    "'%s' 프로젝트의 %s가 되었습니다.".formatted(
                            projectName == null ? "" : projectName, ROLE_LABEL.get(event.newRole())),
                    event.actorId()));
        }
    }
}
