CREATE TABLE wish
(
    id               BIGINT      NOT NULL AUTO_INCREMENT,
    member_id        BIGINT      NOT NULL,
    content          TEXT        NOT NULL,
    status           VARCHAR(20) NOT NULL,
    started_on       DATE        NOT NULL,
    element          VARCHAR(20) NOT NULL,
    created_at       DATETIME(6) NOT NULL,
    updated_at       DATETIME(6) NOT NULL,
    active_member_id BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN member_id END) STORED,
    PRIMARY KEY (id),
    INDEX idx_wish_member_status (member_id, status),
    CONSTRAINT uk_wish_active_member UNIQUE (active_member_id)
);
