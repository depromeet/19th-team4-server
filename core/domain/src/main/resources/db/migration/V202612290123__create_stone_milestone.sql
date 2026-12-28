CREATE TABLE stone_milestone
(
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    wish_id      BIGINT      NOT NULL,
    threshold_mm INT         NOT NULL,
    stone_id     BIGINT      NOT NULL,
    achieved_at  DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_stone_milestone_wish_threshold UNIQUE (wish_id, threshold_mm),
    CONSTRAINT chk_stone_milestone_threshold CHECK (threshold_mm IN (200, 500, 1000, 1800, 3000, 5000)),
    CONSTRAINT fk_stone_milestone_stone FOREIGN KEY (stone_id) REFERENCES stone (id) ON DELETE CASCADE
);
