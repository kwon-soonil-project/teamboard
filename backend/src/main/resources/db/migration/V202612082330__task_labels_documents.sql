-- 작업 라벨(프로젝트별)과 작업↔문서 연결
CREATE TABLE labels (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    project_id BIGINT      NOT NULL,
    name       VARCHAR(30) NOT NULL,
    color      VARCHAR(7)  NOT NULL COMMENT '#RRGGBB',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_labels_project_name UNIQUE (project_id, name),
    CONSTRAINT fk_labels_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE task_labels (
    task_id  BIGINT NOT NULL,
    label_id BIGINT NOT NULL,
    PRIMARY KEY (task_id, label_id),
    INDEX idx_task_labels_label (label_id),
    CONSTRAINT fk_task_labels_task FOREIGN KEY (task_id) REFERENCES tasks (id) ON DELETE CASCADE,
    CONSTRAINT fk_task_labels_label FOREIGN KEY (label_id) REFERENCES labels (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- 문서는 휴지통(soft delete)에 가도 연결은 남기고, 응답에서만 뺍니다. 완전히 지워지면 함께 지워집니다.
CREATE TABLE task_documents (
    task_id     BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    PRIMARY KEY (task_id, document_id),
    INDEX idx_task_documents_document (document_id),
    CONSTRAINT fk_task_documents_task FOREIGN KEY (task_id) REFERENCES tasks (id) ON DELETE CASCADE,
    CONSTRAINT fk_task_documents_document FOREIGN KEY (document_id) REFERENCES documents (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
