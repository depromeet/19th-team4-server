-- 현재 사주가 바뀌었을 수 있어, 주춧돌에 실제로 사용한 이미지의 일간만 복원한다.
UPDATE stone s
JOIN stone_asset a ON a.type = s.asset_type AND a.asset_no = s.asset_no
SET s.day_stem = a.day_stem
WHERE s.type = 'FOUNDATION' AND s.day_stem IS NULL;

-- 웹 556c9a2의 tower-height.ts hashId(id, salt)를 재현한다.
-- salt 0은 높이, 1은 좌우 위치다. Math.imul과 같은 하위 32비트만 남긴다.
CREATE TEMPORARY TABLE legacy_stone_hash (
    stone_id BIGINT NOT NULL,
    salt INT NOT NULL,
    t BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (stone_id, salt)
);

INSERT INTO legacy_stone_hash (stone_id, salt, t)
SELECT s.id, salts.salt, ((s.id & 4294967295) + salts.salt * 2654435769 + 1831565813) & 4294967295
FROM stone s CROSS JOIN (SELECT 0 AS salt UNION ALL SELECT 1) salts
WHERE s.status = 'STACKED' AND s.height_mm IS NULL;

UPDATE legacy_stone_hash SET t = ((t ^ (t >> 15)) * (t | 1)) & 4294967295;
UPDATE legacy_stone_hash SET t = (t ^ (t + (((t ^ (t >> 7)) * (t | 61)) & 4294967295))) & 4294967295;
UPDATE legacy_stone_hash SET t = t ^ (t >> 14);

UPDATE stone s
JOIN (
    SELECT stone_id, MAX(IF(salt = 0, t, NULL)) AS h, MAX(IF(salt = 1, t, NULL)) AS x
    FROM legacy_stone_hash GROUP BY stone_id
) legacy ON legacy.stone_id = s.id
SET s.height_mm = 25 + MOD(legacy.h, 6),
    s.horizontal_offset_percent = IF(s.type = 'FOUNDATION', 0,
        IF((legacy.x & 8) = 0, -1, 1) * CAST(1 + MOD(legacy.x, 8) AS SIGNED))
WHERE s.height_mm IS NULL;

DROP TEMPORARY TABLE legacy_stone_hash;
