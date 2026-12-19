-- 저장한 결과마다 모양을 남겨, 경로를 바꿔도 이미 만든 결과를 만든 모양대로 돌려준다. 기존 행은 모두 LLM 경로의 결과다
ALTER TABLE saju_analysis
    ADD COLUMN result_format VARCHAR(20) NOT NULL DEFAULT 'LLM_V1';

-- 엔진 운세는 원본(시간대 점수, 문장, 재료, 미션 열쇠)을 함께 저장한다.
-- 엔진 문장은 초고면 null이라 엔진이 주는 문장 칸은 NULL을 허용한다
ALTER TABLE daily_fortune
    ADD COLUMN result_format VARCHAR(20) NOT NULL DEFAULT 'LLM_V1',
    ADD COLUMN engine_result JSON NULL,
    MODIFY headline VARCHAR(255) NULL,
    MODIFY lucky_item VARCHAR(255) NULL,
    MODIFY lucky_color VARCHAR(255) NULL,
    MODIFY lucky_direction VARCHAR(255) NULL;
