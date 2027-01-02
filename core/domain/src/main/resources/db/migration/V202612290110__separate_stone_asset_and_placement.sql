-- 구버전은 이미지 종류를 쓰지 않는다. 이때만 기존 돌 역할을 이미지 종류로 사용한다.
ALTER TABLE stone
    ADD COLUMN asset_type VARCHAR(20) NULL DEFAULT (IF(asset_no IS NULL, NULL, type)),
    ADD COLUMN day_stem VARCHAR(20) NULL,
    ADD COLUMN height_mm INT NULL,
    ADD COLUMN horizontal_offset_percent INT NULL;

UPDATE stone SET asset_type = type WHERE asset_no IS NOT NULL AND asset_type IS NULL;

ALTER TABLE stone
    DROP FOREIGN KEY fk_stone_stone_asset,
    ADD CONSTRAINT fk_stone_image FOREIGN KEY (asset_type, asset_no) REFERENCES stone_asset (type, asset_no),
    ADD CONSTRAINT chk_stone_image_pair CHECK ((asset_type IS NULL) = (asset_no IS NULL)),
    ADD CONSTRAINT chk_stone_image_role CHECK (type = 'MISSION' OR asset_type = 'FOUNDATION'),
    ADD CONSTRAINT chk_stone_day_stem CHECK (type = 'FOUNDATION' OR day_stem IS NULL),
    -- 구버전이 쓴 STACKED 행은 보정 전까지 두 값이 모두 NULL일 수 있다.
    ADD CONSTRAINT chk_stone_placement CHECK (
        (height_mm IS NULL AND horizontal_offset_percent IS NULL)
        OR (status = 'STACKED' AND height_mm IS NOT NULL AND horizontal_offset_percent IS NOT NULL
            AND height_mm BETWEEN 25 AND 30
            AND ((type = 'FOUNDATION' AND horizontal_offset_percent = 0)
              OR (type = 'MISSION' AND ABS(horizontal_offset_percent) BETWEEN 1 AND 8)))
    );
