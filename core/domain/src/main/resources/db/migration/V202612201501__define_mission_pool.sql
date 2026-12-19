ALTER TABLE mission
    ADD COLUMN code        VARCHAR(64)  NOT NULL AFTER id,
    ADD COLUMN tone        VARCHAR(16)  NOT NULL AFTER element,
    ADD COLUMN means       VARCHAR(16)  NOT NULL AFTER tone,
    ADD COLUMN writer_hint VARCHAR(255) NOT NULL AFTER illustration_url,
    ADD COLUMN retired_at  DATETIME(6)  NULL AFTER is_active,
    ADD COLUMN updated_at  DATETIME(6)  NOT NULL AFTER created_at,
    MODIFY COLUMN duration_minutes INT NOT NULL,
    DROP COLUMN recommended_time,
    ADD CONSTRAINT uk_mission_code UNIQUE (code),
    ADD CONSTRAINT ck_mission_retired CHECK ((is_active = TRUE) = (retired_at IS NULL));
