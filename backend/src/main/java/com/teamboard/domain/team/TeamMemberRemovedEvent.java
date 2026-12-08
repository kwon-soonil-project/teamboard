package com.teamboard.domain.team;

/** 팀에서 사용자가 빠졌을 때(제거·탈퇴) 같은 트랜잭션 안에서 발행합니다. 프로젝트 멤버십 정리에 씁니다. */
public record TeamMemberRemovedEvent(Long teamId, Long userId, Long actorId) {
}
