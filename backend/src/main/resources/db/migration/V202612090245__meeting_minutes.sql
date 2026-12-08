-- 회의록 문서 연결: 반복 회의는 회차마다 회의록을 따로 둘 수 있게 meeting_exceptions 에도 칸을 둡니다.
-- 문서가 지워지면(행 삭제) 연결만 풀립니다.

ALTER TABLE meeting_exceptions
    ADD COLUMN minutes_document_id BIGINT NULL COMMENT '이 회차의 회의록 문서 (documents.id)' AFTER meeting_url;

UPDATE meetings
SET minutes_document_id = NULL
WHERE minutes_document_id IS NOT NULL
  AND minutes_document_id NOT IN (SELECT id FROM documents);

ALTER TABLE meetings
    ADD CONSTRAINT fk_meetings_minutes FOREIGN KEY (minutes_document_id) REFERENCES documents (id) ON DELETE SET NULL;

ALTER TABLE meeting_exceptions
    ADD CONSTRAINT fk_meeting_exceptions_minutes FOREIGN KEY (minutes_document_id) REFERENCES documents (id) ON DELETE SET NULL;
