package com.teamboard.domain.team;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface TeamInvitationRepository extends JpaRepository<TeamInvitation, Long> {

    Optional<TeamInvitation> findByToken(String token);

    /** 수락할 때 used_count를 안전하게 올리기 위해 행을 잠급니다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from TeamInvitation i where i.token = :token")
    Optional<TeamInvitation> findByTokenForUpdate(String token);

    @Query("""
            select i from TeamInvitation i
            where i.teamId = :teamId and i.status = com.teamboard.domain.team.InvitationStatus.PENDING
              and i.expiresAt > :now
            order by i.createdAt desc
            """)
    List<TeamInvitation> findPending(Long teamId, LocalDateTime now);

    @Query("""
            select i from TeamInvitation i
            where i.type = com.teamboard.domain.team.InvitationType.EMAIL and lower(i.email) = lower(:email)
              and i.status = com.teamboard.domain.team.InvitationStatus.PENDING and i.expiresAt > :now
            order by i.createdAt desc
            """)
    List<TeamInvitation> findPendingByEmail(String email, LocalDateTime now);

    @Query("""
            select i from TeamInvitation i
            where i.teamId = :teamId and i.type = com.teamboard.domain.team.InvitationType.EMAIL
              and lower(i.email) = lower(:email) and i.status = com.teamboard.domain.team.InvitationStatus.PENDING
            """)
    List<TeamInvitation> findPendingByTeamAndEmail(Long teamId, String email);
}
