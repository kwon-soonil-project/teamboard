-- 프로젝트 보관(ARCHIVED 이전 상태 기억)과 휴지통(소프트 삭제, 30일 뒤 영구 삭제)
ALTER TABLE projects
    ADD COLUMN status_before_archive VARCHAR(20) NULL AFTER status,
    ADD COLUMN deleted_at DATETIME(6) NULL,
    ADD COLUMN deleted_by BIGINT NULL,
    ADD INDEX idx_projects_team_deleted (team_id, deleted_at);
