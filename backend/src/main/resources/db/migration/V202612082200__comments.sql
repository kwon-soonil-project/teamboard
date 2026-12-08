-- 문서·작업 댓글과 답글, @멘션
-- target_type(DOCUMENT/TASK) + target_id 로 대상에 붙는 다형 연결이라 대상 FK는 두지 않습니다.
-- 답글은 한 단계만(parent_id 는 최상위 댓글). 삭제는 deleted_at(답글이 남아 있으면 "삭제된 댓글"로 보임).

CREATE TABLE comments (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    project_id  BIGINT      NOT NULL,
    target_type VARCHAR(20) NOT NULL,
    target_id   BIGINT      NOT NULL,
    parent_id   BIGINT      NULL,
    author_id   BIGINT      NOT NULL,
    content     TEXT        NOT NULL,
    edited_at   DATETIME(6) NULL,
    deleted_at  DATETIME(6) NULL,
    created_at  DATETIME(6) NOT NULL,
    updated_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_comments_target (project_id, target_type, target_id, id),
    INDEX idx_comments_parent (parent_id),
    CONSTRAINT fk_comments_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_comments_author FOREIGN KEY (author_id) REFERENCES users (id),
    CONSTRAINT fk_comments_parent FOREIGN KEY (parent_id) REFERENCES comments (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE comment_mentions (
    comment_id BIGINT NOT NULL,
    user_id    BIGINT NOT NULL,
    PRIMARY KEY (comment_id, user_id),
    INDEX idx_comment_mentions_user (user_id),
    CONSTRAINT fk_comment_mentions_comment FOREIGN KEY (comment_id) REFERENCES comments (id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_mentions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
