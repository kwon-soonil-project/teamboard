-- 브라우저 알림(Web Push) 구독, VAPID 키, 작업 마감 하루 전 알림 발송 기록.

CREATE TABLE push_subscriptions (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    user_id       BIGINT        NOT NULL,
    endpoint      VARCHAR(2048) NOT NULL,
    endpoint_hash CHAR(64)      NOT NULL,
    p256dh        VARCHAR(200)  NOT NULL,
    auth          VARCHAR(100)  NOT NULL,
    user_agent    VARCHAR(300)  NULL,
    created_at    DATETIME(6)   NOT NULL,
    updated_at    DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_push_subscriptions_endpoint (endpoint_hash),
    KEY idx_push_subscriptions_user (user_id),
    CONSTRAINT fk_push_subscriptions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- WEBPUSH_PUBLIC_KEY/WEBPUSH_PRIVATE_KEY 설정이 없을 때 서버가 처음 한 번 만들어 두는 키
CREATE TABLE web_push_vapid_keys (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    public_key  VARCHAR(100) NOT NULL,
    private_key VARCHAR(100) NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE task_due_reminder_logs (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    task_id    BIGINT      NOT NULL,
    due_date   DATE        NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_due_reminder_logs (task_id, due_date),
    KEY idx_task_due_reminder_logs_due (due_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
