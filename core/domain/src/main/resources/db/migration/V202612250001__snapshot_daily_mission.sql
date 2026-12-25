ALTER TABLE mission
    MODIFY COLUMN updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6);

-- Keep columns nullable for assignments written by an older instance during deployment.
ALTER TABLE daily_mission
    ADD COLUMN snapshot_code VARCHAR(64),
    ADD COLUMN snapshot_element VARCHAR(16),
    ADD COLUMN snapshot_title VARCHAR(255),
    ADD COLUMN snapshot_description TEXT,
    ADD COLUMN snapshot_means VARCHAR(16),
    ADD COLUMN snapshot_writer_hint VARCHAR(255),
    ADD COLUMN snapshot_duration_minutes INT,
    ADD COLUMN snapshot_recommended_time VARCHAR(32),
    ADD COLUMN snapshot_illustration_url VARCHAR(512);

UPDATE daily_mission d JOIN mission m ON m.id = d.mission_id
SET d.snapshot_code = m.code,
    d.snapshot_element = m.element,
    d.snapshot_title = m.title,
    d.snapshot_description = m.description,
    d.snapshot_means = m.means,
    d.snapshot_writer_hint = m.writer_hint,
    d.snapshot_duration_minutes = m.duration_minutes,
    d.snapshot_recommended_time = m.recommended_time,
    d.snapshot_illustration_url = m.illustration_url
WHERE d.snapshot_title IS NULL;
