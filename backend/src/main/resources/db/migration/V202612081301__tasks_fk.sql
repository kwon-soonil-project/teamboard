-- 작업·마일스톤이 projects(id)·users(id)를 가리키는 FK.
-- 프로젝트를 지우면 마일스톤·작업·담당자도 함께 지워집니다(ON DELETE CASCADE).
-- 사용자는 실제로 지우지 않고 status=DELETED로 두므로, 작성자 FK는 기본(RESTRICT)으로 둡니다.
ALTER TABLE milestones
    ADD CONSTRAINT fk_milestones_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_milestones_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE tasks
    ADD CONSTRAINT fk_tasks_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_tasks_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE task_assignees
    ADD CONSTRAINT fk_task_assignees_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;
