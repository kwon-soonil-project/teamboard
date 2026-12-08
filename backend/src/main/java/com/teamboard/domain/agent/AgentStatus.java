package com.teamboard.domain.agent;

public enum AgentStatus {
    /** 키로 API 를 쓸 수 있음 */
    ACTIVE,
    /** 잠시 끔. 키는 남아 있지만 모두 거부됩니다. 다시 켤 수 있습니다. */
    DISABLED,
    /** 팀에서 뺌. 키는 모두 폐기되고 되돌릴 수 없습니다. */
    REMOVED
}
