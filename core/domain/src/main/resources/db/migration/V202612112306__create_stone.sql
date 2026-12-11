CREATE TABLE stone
(
    id               BIGINT      NOT NULL AUTO_INCREMENT,
    wish_id          BIGINT      NOT NULL,
    member_id        BIGINT      NOT NULL,
    daily_mission_id BIGINT      NULL,
    type             VARCHAR(20) NOT NULL,
    element          VARCHAR(20) NOT NULL,
    status           VARCHAR(20) NOT NULL,
    stack_order      INT         NULL,
    stone_date       DATE        NOT NULL,
    granted_at       DATETIME(6) NOT NULL,
    stacked_at       DATETIME(6) NULL,
    created_at       DATETIME(6) NOT NULL,
    updated_at       DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_stone_wish_stack_order UNIQUE (wish_id, stack_order),
    CONSTRAINT uk_stone_daily_mission UNIQUE (daily_mission_id),
    CONSTRAINT chk_stone_daily_mission CHECK (
        (type = 'FOUNDATION' AND daily_mission_id IS NULL)
        OR (type <> 'FOUNDATION' AND daily_mission_id IS NOT NULL)
    )
);
