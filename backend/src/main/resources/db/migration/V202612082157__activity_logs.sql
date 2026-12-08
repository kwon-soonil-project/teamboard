-- 프로젝트 활동 기록 (누가 언제 무엇을 바꿨는지).
-- 대상(작업·문서 등)이 지워져도 기록은 남도록 대상 FK 는 두지 않고 제목을 함께 저장합니다.

CREATE TABLE activity_logs (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    project_id   BIGINT       NOT NULL,
    actor_id     BIGINT       NULL,
    action       VARCHAR(40)  NOT NULL,
    target_type  VARCHAR(20)  NOT NULL,
    target_id    BIGINT       NULL,
    target_title VARCHAR(255) NULL,
    detail       VARCHAR(255) NULL,
    occurred_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_activity_logs_project (project_id, id),
    KEY idx_activity_logs_target (project_id, target_type, target_id, id),
    KEY idx_activity_logs_actor (actor_id, id),
    CONSTRAINT fk_activity_logs_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_activity_logs_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
