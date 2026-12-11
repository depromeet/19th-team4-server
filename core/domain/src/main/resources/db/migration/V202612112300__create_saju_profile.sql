CREATE TABLE saju_profile
(
    member_id            BIGINT      NOT NULL,
    claimed_analysis_id  BIGINT      NOT NULL,
    current_analysis_id  BIGINT      NOT NULL,
    latest_edit_id       BIGINT      NULL,
    created_at           DATETIME(6) NOT NULL,
    updated_at           DATETIME(6) NOT NULL,
    PRIMARY KEY (member_id)
);
