CREATE TABLE saju_analysis
(
    id               BIGINT      NOT NULL AUTO_INCREMENT,
    request_key      CHAR(36)    NOT NULL,
    member_id        BIGINT      NULL,
    status           VARCHAR(20) NOT NULL,
    attempt          INT         NOT NULL,
    concern_category VARCHAR(20) NULL,
    target_year      INT         NOT NULL,
    input_snapshot   JSON        NOT NULL,
    result           JSON        NULL,
    started_at       DATETIME(6) NOT NULL,
    completed_at     DATETIME(6) NULL,
    created_at       DATETIME(6) NOT NULL,
    updated_at       DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_saju_analysis_request_key UNIQUE (request_key),
    CONSTRAINT fk_saju_analysis_member FOREIGN KEY (member_id) REFERENCES member (id)
);
