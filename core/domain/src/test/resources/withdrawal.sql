-- 행 ID를 회원 ID와 맞춰 어느 회원의 기록이 남았는지 확인한다.
INSERT INTO member (id, created_at, updated_at) VALUES (1, NOW(), NOW()), (2, NOW(), NOW());

INSERT INTO saju_analysis
    (id, request_key, member_id, status, attempt, target_year, input_snapshot, started_at, created_at, updated_at)
SELECT id, UUID(), id, 'COMPLETED', 1, 2026, '{}', NOW(), NOW(), NOW() FROM member
UNION ALL
SELECT 3, UUID(), NULL, 'COMPLETED', 1, 2026, '{}', NOW(), NOW(), NOW();

INSERT INTO saju_profile (member_id, claimed_analysis_id, current_analysis_id, created_at, updated_at)
SELECT id, id, id, NOW(), NOW() FROM member;

INSERT INTO wish (id, member_id, content, status, started_on, element, created_at, updated_at)
SELECT id, id, '행복하기', 'ACTIVE', CURDATE(), 'FIRE', NOW(), NOW() FROM member;

INSERT INTO mission (id, element, title, description, is_active, created_at)
VALUES (1, 'FIRE', '산책', '10분 걷기', TRUE, NOW());

INSERT INTO daily_mission
    (id, member_id, wish_id, mission_id, mission_date, foundation_element, draw_no, status, completed_at, created_at)
SELECT id, id, id, 1, CURDATE(), 'FIRE', 1, 'COMPLETED', NOW(), NOW() FROM member;

INSERT INTO mission_record (id, daily_mission_id, content, created_at)
SELECT id, id, '실천 완료', NOW() FROM daily_mission;

INSERT INTO stone
    (id, wish_id, member_id, daily_mission_id, type, element, asset_no, status, stone_date, granted_at, created_at, updated_at)
SELECT id, id, id, id, 'MISSION', 'FIRE', 1, 'RECEIVED', CURDATE(), NOW(), NOW(), NOW() FROM member;

INSERT INTO daily_fortune
    (id, member_id, fortune_date, day_ganji, time_scores, advice_title, advice_body, good_point, caution_point,
     calculation_engine, created_at, updated_at)
SELECT id, id, CURDATE(), '갑자', '{}', '조언', '내용', '장점', '주의', 'test', NOW(), NOW() FROM member;
