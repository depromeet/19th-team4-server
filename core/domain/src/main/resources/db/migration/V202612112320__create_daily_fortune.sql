CREATE TABLE daily_fortune
(
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    member_id          BIGINT       NOT NULL,
    fortune_date       DATE         NOT NULL,
    day_ganji          VARCHAR(2)   NOT NULL,
    time_scores        JSON         NOT NULL,
    headline           VARCHAR(255) NOT NULL,
    advice_title       VARCHAR(255) NOT NULL,
    advice_body        TEXT         NOT NULL,
    good_point         VARCHAR(255) NOT NULL,
    caution_point      VARCHAR(255) NOT NULL,
    lucky_item         VARCHAR(255) NOT NULL,
    lucky_color        VARCHAR(255) NOT NULL,
    lucky_direction    VARCHAR(255) NOT NULL,
    calculation_engine VARCHAR(100) NOT NULL,
    created_at         DATETIME(6)  NOT NULL,
    updated_at         DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_daily_fortune_member_date UNIQUE (member_id, fortune_date)
);
