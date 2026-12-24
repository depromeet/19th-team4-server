ALTER TABLE mission
    ADD COLUMN code        VARCHAR(64)  NULL AFTER id,
    ADD COLUMN tone        VARCHAR(16)  NULL AFTER element,
    ADD COLUMN means       VARCHAR(16)  NULL AFTER tone,
    ADD COLUMN writer_hint VARCHAR(255) NULL AFTER illustration_url,
    ADD COLUMN retired_at  DATETIME(6)  NULL AFTER is_active,
    ADD COLUMN updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) AFTER created_at,
    ADD CONSTRAINT uk_mission_code UNIQUE (code),
    ADD CONSTRAINT ck_mission_retired CHECK (code IS NULL OR (is_active = TRUE) = (retired_at IS NULL));
