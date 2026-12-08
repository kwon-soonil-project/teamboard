-- 팀별 문서 카테고리. 기본 카테고리(PLAN/DESIGN/DEV/MEETING/ETC)는 이름을 바꿨을 때만 행이 생기고,
-- 팀이 추가한 카테고리(C1, C2 ...)는 항상 행이 있습니다. documents.category 에는 코드를 저장합니다.
CREATE TABLE document_categories (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    team_id    BIGINT      NOT NULL,
    code       VARCHAR(20) NOT NULL,
    name       VARCHAR(30) NOT NULL,
    sort_order INT         NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_document_categories_code (team_id, code),
    CONSTRAINT fk_document_categories_team FOREIGN KEY (team_id) REFERENCES teams (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
