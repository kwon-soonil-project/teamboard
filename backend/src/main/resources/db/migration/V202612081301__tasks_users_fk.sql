-- 작업·마일스톤이 users(id)를 가리키는 FK. (projects FK는 팀·프로젝트 마이그레이션이 합쳐진 뒤 추가)
-- 사용자는 실제로 지우지 않고 status=DELETED로 두므로, 작성자 FK는 기본(RESTRICT)으로 둡니다.
ALTER TABLE milestones
    ADD CONSTRAINT fk_milestones_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE tasks
    ADD CONSTRAINT fk_tasks_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE task_assignees
    ADD CONSTRAINT fk_task_assignees_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;
