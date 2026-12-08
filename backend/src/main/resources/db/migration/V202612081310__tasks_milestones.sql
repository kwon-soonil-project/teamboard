-- 작업·마일스톤·작업 담당자
-- projects·users 테이블 FK는 팀·프로젝트, 로그인 마이그레이션이 합쳐진 뒤 추가합니다.

CREATE TABLE milestones (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    project_id  BIGINT       NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description TEXT         NULL,
    due_date    DATE         NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    created_by  BIGINT       NOT NULL,
    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_milestones_project (project_id, due_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE tasks (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    project_id   BIGINT       NOT NULL,
    milestone_id BIGINT       NULL,
    parent_id    BIGINT       NULL,
    title        VARCHAR(200) NOT NULL,
    description  TEXT         NULL,
    status       VARCHAR(20)  NOT NULL DEFAULT 'TODO',
    priority     VARCHAR(20)  NOT NULL DEFAULT 'MEDIUM',
    start_date   DATE         NULL,
    due_date     DATE         NULL,
    progress     INT          NOT NULL DEFAULT 0,
    sort_order   DOUBLE       NOT NULL DEFAULT 0,
    created_by   BIGINT       NOT NULL,
    version      BIGINT       NOT NULL DEFAULT 0,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_tasks_project_status (project_id, status, sort_order),
    INDEX idx_tasks_project_dates (project_id, start_date, due_date),
    CONSTRAINT fk_tasks_milestone FOREIGN KEY (milestone_id) REFERENCES milestones (id) ON DELETE SET NULL,
    CONSTRAINT fk_tasks_parent FOREIGN KEY (parent_id) REFERENCES tasks (id) ON DELETE CASCADE,
    CONSTRAINT ck_tasks_progress CHECK (progress BETWEEN 0 AND 100)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE task_assignees (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    task_id     BIGINT      NOT NULL,
    user_id     BIGINT      NOT NULL,
    assigned_at DATETIME(6) NOT NULL,
    created_at  DATETIME(6) NOT NULL,
    updated_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_assignees (task_id, user_id),
    INDEX idx_task_assignees_user (user_id),
    CONSTRAINT fk_task_assignees_task FOREIGN KEY (task_id) REFERENCES tasks (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
