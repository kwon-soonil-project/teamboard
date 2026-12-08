-- AI 에이전트 팀원: 에이전트도 users 행 하나(account_type = AGENT)이고, 팀 소속·키는 아래 테이블에 둡니다.

ALTER TABLE users
    ADD COLUMN account_type VARCHAR(20) NOT NULL DEFAULT 'HUMAN' COMMENT 'HUMAN / AGENT' AFTER name;

CREATE TABLE agents (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL,
    team_id     BIGINT       NOT NULL COMMENT '에이전트는 한 팀에만 속합니다',
    description VARCHAR(300) NULL,
    status      VARCHAR(20)  NOT NULL COMMENT 'ACTIVE / DISABLED / REMOVED',
    created_by  BIGINT       NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_agents_user UNIQUE (user_id),
    CONSTRAINT fk_agents_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_agents_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE CASCADE,
    CONSTRAINT fk_agents_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    INDEX idx_agents_team (team_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE agent_api_keys (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    agent_id     BIGINT       NOT NULL,
    name         VARCHAR(100) NOT NULL COMMENT '예: 내 노트북 Claude',
    prefix       CHAR(8)      NOT NULL COMMENT '키를 알아보기 위한 앞부분 (tb_agent_{prefix}_...)',
    key_hash     CHAR(64)     NOT NULL COMMENT '키 원문이 아닌 SHA-256 해시',
    expires_at   DATETIME(6)  NULL,
    last_used_at DATETIME(6)  NULL,
    revoked_at   DATETIME(6)  NULL,
    created_by   BIGINT       NOT NULL,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_agent_api_keys_prefix UNIQUE (prefix),
    CONSTRAINT uk_agent_api_keys_hash UNIQUE (key_hash),
    CONSTRAINT fk_agent_api_keys_agent FOREIGN KEY (agent_id) REFERENCES agents (id) ON DELETE CASCADE,
    CONSTRAINT fk_agent_api_keys_created_by FOREIGN KEY (created_by) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
