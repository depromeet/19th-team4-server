-- #74의 높이 보정이 끝나지 않은 경우 SUM이 NULL을 건너뛰어 달성 돌을 잘못 기록하지 않도록 검증한다.
CREATE TEMPORARY TABLE stone_height_check (
    missing_count BIGINT NOT NULL CHECK (missing_count = 0)
);
INSERT INTO stone_height_check
SELECT COUNT(*) FROM stone WHERE status = 'STACKED' AND height_mm IS NULL;
DROP TEMPORARY TABLE stone_height_check;

-- 지급 순서가 아닌 실제 쌓은 순서로 누적한다. 지난 단계는 이력만 만들고 화면을 다시 띄우지 않는다.
INSERT INTO stone_milestone (wish_id, threshold_mm, stone_id, achieved_at)
WITH tower AS (
    SELECT id, wish_id, stacked_at, height_mm,
           SUM(height_mm) OVER (PARTITION BY wish_id ORDER BY stack_order ROWS UNBOUNDED PRECEDING) AS total_mm
    FROM stone
    WHERE status = 'STACKED'
), thresholds AS (
    SELECT 200 AS mm UNION ALL SELECT 500 UNION ALL SELECT 1000
    UNION ALL SELECT 1800 UNION ALL SELECT 3000 UNION ALL SELECT 5000
)
SELECT t.wish_id, m.mm, t.id, t.stacked_at
FROM tower t
JOIN thresholds m ON t.total_mm - t.height_mm < m.mm AND m.mm <= t.total_mm
LEFT JOIN stone_milestone previous ON previous.wish_id = t.wish_id AND previous.threshold_mm = m.mm
WHERE previous.id IS NULL;
