-- 알림함과 회의 30분 전 알림 발송 기록.
-- users·projects·meetings 를 가리키는 FK 는 그 테이블이 main 에 들어온 뒤 별도 마이그레이션으로 추가합니다.

CREATE TABLE notifications (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL,
    type        VARCHAR(40)  NOT NULL,
    project_id  BIGINT       NULL,
    target_type VARCHAR(30)  NULL,
    target_id   BIGINT       NULL,
    actor_id    BIGINT       NULL,
    message     VARCHAR(500) NOT NULL,
    read_at     DATETIME(6)  NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_notifications_user_id (user_id, id),
    KEY idx_notifications_user_unread (user_id, read_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE meeting_reminder_logs (
    id                  BIGINT      NOT NULL AUTO_INCREMENT,
    meeting_id          BIGINT      NOT NULL,
    occurrence_start_at DATETIME(6) NOT NULL,
    created_at          DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_meeting_reminder_logs (meeting_id, occurrence_start_at),
    KEY idx_meeting_reminder_logs_start (occurrence_start_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
