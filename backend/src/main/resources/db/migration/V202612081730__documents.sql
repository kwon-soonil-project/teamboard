-- 문서 기능: 문서, 버전 기록, 템플릿, 첨부파일
-- 프로젝트가 지워지면(DB cascade) 문서·버전·템플릿·첨부 정보도 함께 지워집니다. 스토리지의 파일은 남으니 따로 정리합니다.

CREATE TABLE documents (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    project_id         BIGINT       NOT NULL,
    parent_id          BIGINT       NULL COMMENT '상위 문서 (한 단계만 허용)',
    title              VARCHAR(200) NOT NULL,
    category           VARCHAR(20)  NOT NULL COMMENT 'PLAN/DESIGN/DEV/MEETING/ETC',
    sort_order         INT          NOT NULL DEFAULT 0,
    content            MEDIUMTEXT   NULL COMMENT 'Markdown 스냅샷 (검색·미리보기·버전 비교용)',
    yjs_state          LONGBLOB     NULL COMMENT '동시 편집 원본 (Yjs 업데이트)',
    author_id          BIGINT       NOT NULL,
    last_editor_id     BIGINT       NULL,
    content_updated_at DATETIME(6)  NULL,
    version            BIGINT       NOT NULL DEFAULT 0 COMMENT '제목·카테고리 수정용 낙관적 락',
    deleted_at         DATETIME(6)  NULL,
    created_at         DATETIME(6)  NOT NULL,
    updated_at         DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_documents_project (project_id, deleted_at, parent_id, sort_order),
    CONSTRAINT fk_documents_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_documents_parent FOREIGN KEY (parent_id) REFERENCES documents (id) ON DELETE CASCADE,
    CONSTRAINT fk_documents_author FOREIGN KEY (author_id) REFERENCES users (id),
    CONSTRAINT fk_documents_last_editor FOREIGN KEY (last_editor_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE document_revisions (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    document_id  BIGINT       NOT NULL,
    revision_no  INT          NOT NULL,
    title        VARCHAR(200) NOT NULL,
    content      MEDIUMTEXT   NULL,
    yjs_state    LONGBLOB     NULL,
    editor_id    BIGINT       NULL,
    change_note  VARCHAR(200) NULL,
    auto_saved   BOOLEAN      NOT NULL DEFAULT FALSE COMMENT 'true: 10분 자동 버전, false: 직접 저장·복원',
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_document_revisions_no (document_id, revision_no),
    CONSTRAINT fk_document_revisions_document FOREIGN KEY (document_id) REFERENCES documents (id) ON DELETE CASCADE,
    CONSTRAINT fk_document_revisions_editor FOREIGN KEY (editor_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE document_templates (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    project_id  BIGINT       NULL COMMENT 'NULL 이면 모든 프로젝트에서 쓰는 기본 템플릿',
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(300) NULL,
    category    VARCHAR(20)  NOT NULL,
    content     MEDIUMTEXT   NOT NULL COMMENT 'Markdown',
    created_by  BIGINT       NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_document_templates_project (project_id),
    CONSTRAINT fk_document_templates_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_document_templates_creator FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE attachments (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    project_id   BIGINT       NOT NULL,
    target_type  VARCHAR(20)  NOT NULL COMMENT 'DOCUMENT (추후 TASK 등)',
    target_id    BIGINT       NOT NULL,
    file_name    VARCHAR(255) NOT NULL,
    content_type VARCHAR(150) NULL,
    size         BIGINT       NOT NULL,
    storage_key  VARCHAR(500) NOT NULL,
    uploader_id  BIGINT       NOT NULL,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_attachments_storage_key (storage_key),
    KEY idx_attachments_target (target_type, target_id),
    CONSTRAINT fk_attachments_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_attachments_uploader FOREIGN KEY (uploader_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 기본 템플릿
INSERT INTO document_templates (project_id, name, description, category, content, created_at, updated_at) VALUES
(NULL, '회의록', '회의 일시·참석자·안건·결정 사항·할 일', 'MEETING',
 '# 회의록\n\n- 일시: \n- 장소: \n- 참석자: \n\n## 안건\n\n1. \n\n## 논의 내용\n\n- \n\n## 결정 사항\n\n- \n\n## 할 일\n\n- 담당자 / 마감일 / 내용\n', NOW(6), NOW(6)),
(NULL, '기획서', '배경·목표·범위·일정을 정리하는 기획 문서', 'PLAN',
 '# 기획서\n\n## 배경\n\n\n## 목표\n\n- \n\n## 범위\n\n### 포함\n\n- \n\n### 제외\n\n- \n\n## 일정\n\n- 단계 / 기간 / 담당\n', NOW(6), NOW(6)),
(NULL, '기능 명세', '기능별 요구 사항과 화면·예외 처리', 'DESIGN',
 '# 기능 명세\n\n## 개요\n\n\n## 사용자 시나리오\n\n1. \n\n## 요구 사항\n\n- \n\n## 예외 처리\n\n- \n', NOW(6), NOW(6)),
(NULL, 'API 명세', '엔드포인트·요청·응답 정리', 'DEV',
 '# API 명세\n\n## 엔드포인트\n\n### `GET /api/v1/...`\n\n설명:\n\n요청:\n\n```json\n{}\n```\n\n응답:\n\n```json\n{}\n```\n', NOW(6), NOW(6)),
(NULL, '회고', '잘한 점·아쉬운 점·다음에 할 일', 'ETC',
 '# 회고\n\n## 잘한 점\n\n- \n\n## 아쉬운 점\n\n- \n\n## 다음에 해 볼 것\n\n- \n', NOW(6), NOW(6));

-- 회의록 문서 연결 (회의 기능 마이그레이션에서 미뤄 둔 FK). 문서가 지워지면 연결만 끊습니다.
ALTER TABLE meetings
    ADD CONSTRAINT fk_meetings_minutes_document FOREIGN KEY (minutes_document_id) REFERENCES documents (id) ON DELETE SET NULL;
