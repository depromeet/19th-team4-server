ALTER TABLE daily_mission
    ADD COLUMN relaxation       VARCHAR(16) NOT NULL AFTER status,
    ADD COLUMN day_tone         VARCHAR(16) NULL AFTER relaxation,
    ADD COLUMN recommended_time VARCHAR(32) NULL AFTER day_tone,
    MODIFY COLUMN saju_reason TEXT NOT NULL,
    DROP CHECK ck_daily_mission_draw,
    DROP CHECK ck_daily_mission_replaced,
    DROP CHECK ck_daily_mission_reasons,
    ADD CONSTRAINT ck_daily_mission_draw CHECK (draw_no >= 1);
