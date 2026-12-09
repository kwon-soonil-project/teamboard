-- 작업 선후 관계: task_id 는 predecessor_id 가 끝나야 시작할 수 있는 작업(finish-to-start).
-- 같은 프로젝트 안에서만, 순환은 서비스에서 막습니다. 어느 쪽 작업이 지워지면 함께 지워집니다.
CREATE TABLE task_dependencies (
    task_id        BIGINT NOT NULL,
    predecessor_id BIGINT NOT NULL,
    PRIMARY KEY (task_id, predecessor_id),
    INDEX idx_task_dependencies_predecessor (predecessor_id),
    CONSTRAINT fk_task_dependencies_task FOREIGN KEY (task_id) REFERENCES tasks (id) ON DELETE CASCADE,
    CONSTRAINT fk_task_dependencies_predecessor FOREIGN KEY (predecessor_id) REFERENCES tasks (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
