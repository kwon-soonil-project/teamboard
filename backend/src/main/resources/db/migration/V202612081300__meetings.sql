-- 회의 일정 (작업과 별도 관리)
-- 프로젝트를 지우면 회의도 함께 지워집니다 (ON DELETE CASCADE).
-- minutes_document_id 의 documents FK 는 문서 기능이 main 에 들어온 뒤 별도 마이그레이션으로 추가합니다.

CREATE TABLE meetings (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    project_id          BIGINT       NOT NULL,
    title               VARCHAR(200) NOT NULL,
    agenda              TEXT         NULL,
    location            VARCHAR(200) NULL,
    meeting_url         VARCHAR(500) NULL,
    start_at            DATETIME(6)  NOT NULL COMMENT '반복 회의는 첫 회차 시작 시각',
    end_at              DATETIME(6)  NOT NULL,
    recurrence_rule     VARCHAR(255) NULL COMMENT 'RRULE 일부 (FREQ, INTERVAL, BYDAY). NULL 이면 단일 회의',
    recurrence_until    DATE         NULL COMMENT '반복 끝날(포함)',
    minutes_document_id BIGINT       NULL COMMENT '회의록 문서 (documents.id)',
    created_by          BIGINT       NOT NULL,
    version             BIGINT       NOT NULL DEFAULT 0,
    created_at          DATETIME(6)  NOT NULL,
    updated_at          DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_meetings_project_start (project_id, start_at),
    INDEX idx_meetings_project_until (project_id, recurrence_until),
    CONSTRAINT fk_meetings_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE CASCADE,
    CONSTRAINT fk_meetings_creator FOREIGN KEY (created_by) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE meeting_attendees (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    meeting_id   BIGINT      NOT NULL,
    user_id      BIGINT      NOT NULL,
    response     VARCHAR(20) NOT NULL COMMENT 'PENDING(아직 답 없음)/ACCEPTED(참석)/DECLINED(불참)/TENTATIVE(미정)',
    responded_at DATETIME(6) NULL,
    created_at   DATETIME(6) NOT NULL,
    updated_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_meeting_attendees (meeting_id, user_id),
    INDEX idx_meeting_attendees_user (user_id),
    CONSTRAINT fk_meeting_attendees_meeting FOREIGN KEY (meeting_id) REFERENCES meetings (id) ON DELETE CASCADE,
    CONSTRAINT fk_meeting_attendees_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- 반복 회의 중 한 회차만 바꾸거나 취소한 기록. original_start_at 으로 어느 회차인지 찾습니다.
-- 바꾼 값만 채우고, NULL 이면 반복 회의(meetings)의 값을 그대로 씁니다.
CREATE TABLE meeting_exceptions (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    meeting_id        BIGINT       NOT NULL,
    original_start_at DATETIME(6)  NOT NULL,
    start_at          DATETIME(6)  NULL,
    end_at            DATETIME(6)  NULL,
    cancelled         BOOLEAN      NOT NULL DEFAULT FALSE,
    title             VARCHAR(200) NULL,
    agenda            TEXT         NULL,
    location          VARCHAR(200) NULL,
    meeting_url       VARCHAR(500) NULL,
    created_at        DATETIME(6)  NOT NULL,
    updated_at        DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_meeting_exceptions (meeting_id, original_start_at),
    INDEX idx_meeting_exceptions_start (start_at),
    CONSTRAINT fk_meeting_exceptions_meeting FOREIGN KEY (meeting_id) REFERENCES meetings (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
