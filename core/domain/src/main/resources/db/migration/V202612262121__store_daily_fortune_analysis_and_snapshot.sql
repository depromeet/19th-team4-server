-- 엔진 운세(ENGINE_V2)는 만들 때 그날의 사주 분석을 analysis에 굳혀 저장하고, 읽을 때 이 칸만 쓴다.
-- 엔진 응답 원문은 그때 것을 떠 두고 보관만 하므로 engine_result를 engine_snapshot으로 바꾼다.
-- analysis가 빈 행(이 스크립트 앞에 만든 엔진 운세)은 engine_snapshot의 원문에서 다시 옮겨 읽는다
ALTER TABLE daily_fortune
    RENAME COLUMN engine_result TO engine_snapshot,
    ADD COLUMN analysis JSON NULL;
