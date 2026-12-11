CREATE TABLE mission
(
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    element          VARCHAR(16)  NOT NULL,
    title            VARCHAR(255) NOT NULL,
    description      TEXT         NOT NULL,
    duration_minutes INT          NULL,
    recommended_time VARCHAR(32)  NULL,
    illustration_url VARCHAR(512) NULL,
    is_active        BOOLEAN      NOT NULL,
    created_at       DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    INDEX ix_mission_element_active (element, is_active)
);

CREATE TABLE daily_mission
(
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    member_id          BIGINT      NOT NULL,
    wish_id            BIGINT      NOT NULL,
    mission_id         BIGINT      NOT NULL,
    mission_date       DATE        NOT NULL,
    foundation_element VARCHAR(16) NOT NULL,
    draw_no            INT         NOT NULL,
    status             VARCHAR(16) NOT NULL,
    saju_reason        TEXT        NULL,
    wish_reason        TEXT        NULL,
    completed_at       DATETIME(6) NULL,
    created_at         DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_daily_mission_member_date_draw UNIQUE (member_id, mission_date, draw_no),
    CONSTRAINT ck_daily_mission_draw CHECK (draw_no IN (1, 2)),
    CONSTRAINT ck_daily_mission_status CHECK (status IN ('ASSIGNED', 'REPLACED', 'COMPLETED')),
    CONSTRAINT ck_daily_mission_replaced CHECK (status <> 'REPLACED' OR draw_no = 1),
    CONSTRAINT ck_daily_mission_completed CHECK ((status = 'COMPLETED') = (completed_at IS NOT NULL)),
    CONSTRAINT ck_daily_mission_reasons CHECK ((saju_reason IS NULL) = (wish_reason IS NULL))
);

CREATE TABLE mission_record
(
    id               BIGINT      NOT NULL AUTO_INCREMENT,
    daily_mission_id BIGINT      NOT NULL,
    content          VARCHAR(50) NULL,
    created_at       DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_mission_record_daily_mission UNIQUE (daily_mission_id)
);
