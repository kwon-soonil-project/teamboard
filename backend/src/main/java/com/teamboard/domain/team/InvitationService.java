package com.teamboard.domain.team;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.teamboard.domain.notification.NotificationRequest;
import com.teamboard.domain.notification.NotificationService;
import com.teamboard.domain.notification.NotificationType;
import com.teamboard.domain.team.InvitationDtos.AcceptResponse;
import com.teamboard.domain.team.InvitationDtos.CreateInvitationRequest;
import com.teamboard.domain.team.InvitationDtos.InvitationPreview;
import com.teamboard.domain.team.InvitationDtos.InvitationResponse;
import com.teamboard.domain.team.InvitationDtos.MyInvitation;
import com.teamboard.domain.team.UserLookup.UserSummary;
import com.teamboard.global.error.ApiException;
import com.teamboard.global.error.ErrorCode;

/**
 * 팀 초대: 이메일 초대와 공유 링크 두 가지 (참여 코드 없음).
 * 이메일 발송은 아직 하지 않고, 초대받은 사람은 로그인 후 "내 초대"에서 보거나 링크로 들어옵니다.
 */
@Service
@Transactional
public class InvitationService {

    private static final int DEFAULT_EXPIRES_DAYS = 7;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TeamInvitationRepository invitationRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final TeamAccess teamAccess;
    private final UserLookup userLookup;
    private final NotificationService notificationService;
    private final Clock clock;

    public InvitationService(TeamInvitationRepository invitationRepository, TeamRepository teamRepository,
            TeamMemberRepository teamMemberRepository, TeamAccess teamAccess, UserLookup userLookup,
            NotificationService notificationService) {
        this.invitationRepository = invitationRepository;
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.teamAccess = teamAccess;
        this.userLookup = userLookup;
        this.notificationService = notificationService;
        this.clock = Clock.systemDefaultZone();
    }

    public InvitationResponse create(Long teamId, Long actorId, CreateInvitationRequest request) {
        TeamRole actorRole = teamAccess.require(teamId, actorId, TeamRole.ADMIN);
        TeamRole role = request.role() == null ? TeamRole.MEMBER : request.role();
        if (role == TeamRole.OWNER) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "OWNER로 초대할 수 없습니다.");
        }
        if (role == TeamRole.ADMIN && actorRole != TeamRole.OWNER) {
            throw new ApiException(ErrorCode.FORBIDDEN, "ADMIN 초대는 팀 OWNER만 할 수 있습니다.");
        }
        LocalDateTime expiresAt = now().plusDays(
                request.expiresInDays() == null ? DEFAULT_EXPIRES_DAYS : request.expiresInDays());

        TeamInvitation invitation;
        if (request.type() == InvitationType.EMAIL) {
            if (request.email() == null || request.email().isBlank()) {
                throw new ApiException(ErrorCode.INVALID_INPUT, "이메일 초대에는 이메일이 필요합니다.");
            }
            String email = request.email().strip().toLowerCase();
            userLookup.findByEmail(email)
                    .filter(u -> teamMemberRepository.existsByTeamIdAndUserId(teamId, u.id()))
                    .ifPresent(u -> {
                        throw new ApiException(ErrorCode.ALREADY_TEAM_MEMBER);
                    });
            // 같은 이메일로 보낸 이전 초대는 취소하고 새로 만듭니다.
            invitationRepository.findPendingByTeamAndEmail(teamId, email).forEach(TeamInvitation::revoke);
            invitation = TeamInvitation.email(teamId, email, role, newToken(), expiresAt, actorId);
            notifyInvitee(teamId, email, actorId);
        } else {
            invitation = TeamInvitation.link(teamId, role, newToken(), request.maxUses(), expiresAt, actorId);
        }
        return InvitationResponse.of(invitationRepository.save(invitation));
    }

    /** 이미 가입한 사람이면 사이트 알림도 보냅니다. (홈의 "받은 초대"에서 수락) */
    private void notifyInvitee(Long teamId, String email, Long actorId) {
        userLookup.findByEmail(email).ifPresent(invitee -> {
            String teamName = teamRepository.findById(teamId).map(Team::getName).orElse("");
            String inviter = userLookup.find(actorId).map(UserSummary::name).orElse("팀 관리자");
            notificationService.send(new NotificationRequest(List.of(invitee.id()),
                    NotificationType.TEAM_INVITED, null, "TEAM", teamId,
                    "%s님이 '%s' 팀에 초대했습니다.".formatted(inviter, teamName), actorId));
        });
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> pending(Long teamId, Long actorId) {
        teamAccess.require(teamId, actorId, TeamRole.ADMIN);
        return invitationRepository.findPending(teamId, now()).stream().map(InvitationResponse::of).toList();
    }

    public void revoke(Long teamId, Long actorId, Long invitationId) {
        teamAccess.require(teamId, actorId, TeamRole.ADMIN);
        TeamInvitation invitation = invitationRepository.findById(invitationId)
                .filter(i -> i.getTeamId().equals(teamId))
                .orElseThrow(() -> new ApiException(ErrorCode.INVITATION_NOT_FOUND));
        invitation.revoke();
    }

    /** 초대 수락 화면용 미리보기. 토큰을 가진 로그인 사용자면 볼 수 있습니다. */
    public InvitationPreview preview(String token, Long userId) {
        TeamInvitation invitation = invitationRepository.findByToken(token)
                .orElseThrow(() -> new ApiException(ErrorCode.INVITATION_NOT_FOUND));
        Team team = teamRepository.findById(invitation.getTeamId())
                .orElseThrow(() -> new ApiException(ErrorCode.INVITATION_NOT_FOUND));
        String inviterName = userLookup.find(invitation.getInvitedBy()).map(UserSummary::name).orElse(null);
        boolean alreadyMember = teamMemberRepository.existsByTeamIdAndUserId(team.getId(), userId);
        return new InvitationPreview(team.getId(), team.getName(), invitation.getRole(), invitation.getType(),
                inviterName, invitation.isUsable(now()), alreadyMember, invitation.getExpiresAt());
    }

    /**
     * 초대 수락. 이미 팀원이면 아무것도 바꾸지 않고 성공으로 돌려줍니다.
     * 이메일 초대는 로그인한 사용자의 이메일이 초대 이메일과 같아야 합니다.
     */
    public AcceptResponse accept(String token, Long userId) {
        TeamInvitation invitation = invitationRepository.findByTokenForUpdate(token)
                .orElseThrow(() -> new ApiException(ErrorCode.INVITATION_NOT_FOUND));
        Long teamId = invitation.getTeamId();

        var existing = teamMemberRepository.findByTeamIdAndUserId(teamId, userId);
        if (existing.isPresent()) {
            return new AcceptResponse(teamId, existing.get().getRole());
        }
        if (!invitation.isUsable(now())) {
            throw new ApiException(ErrorCode.INVITATION_EXPIRED);
        }
        if (invitation.getType() == InvitationType.EMAIL) {
            String myEmail = userLookup.find(userId).map(UserSummary::email).orElse(null);
            if (myEmail == null || !myEmail.equalsIgnoreCase(invitation.getEmail())) {
                throw new ApiException(ErrorCode.INVITATION_EMAIL_MISMATCH);
            }
        }
        invitation.use();
        teamMemberRepository.save(new TeamMember(teamId, userId, invitation.getRole()));
        return new AcceptResponse(teamId, invitation.getRole());
    }

    /** 내 이메일로 온 대기 중 초대. */
    @Transactional(readOnly = true)
    public List<MyInvitation> myInvitations(Long userId) {
        String email = userLookup.find(userId).map(UserSummary::email).orElse(null);
        if (email == null) {
            return List.of();
        }
        List<TeamInvitation> invitations = invitationRepository.findPendingByEmail(email, now()).stream()
                .filter(i -> !teamMemberRepository.existsByTeamIdAndUserId(i.getTeamId(), userId))
                .toList();
        Map<Long, String> teamNames = teamRepository
                .findAllById(invitations.stream().map(TeamInvitation::getTeamId).distinct().toList()).stream()
                .collect(Collectors.toMap(Team::getId, Team::getName));
        Map<Long, UserSummary> inviters = userLookup
                .findAll(invitations.stream().map(TeamInvitation::getInvitedBy).toList());
        return invitations.stream().map(i -> new MyInvitation(i.getToken(), i.getTeamId(),
                teamNames.get(i.getTeamId()), i.getRole(),
                inviters.containsKey(i.getInvitedBy()) ? inviters.get(i.getInvitedBy()).name() : null,
                i.getExpiresAt())).toList();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
