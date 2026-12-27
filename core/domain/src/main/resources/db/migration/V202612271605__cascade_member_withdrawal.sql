ALTER TABLE social_account
    DROP FOREIGN KEY fk_social_account_member,
    ADD CONSTRAINT fk_social_account_member_cascade
        FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE;

ALTER TABLE refresh_token
    DROP FOREIGN KEY fk_refresh_token_member,
    ADD CONSTRAINT fk_refresh_token_member_cascade
        FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE;

ALTER TABLE saju_analysis
    DROP FOREIGN KEY fk_saju_analysis_member,
    ADD CONSTRAINT fk_saju_analysis_member_cascade
        FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE;

ALTER TABLE saju_profile
    ADD CONSTRAINT fk_saju_profile_member
        FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE;

-- STORED 생성 열의 원본 컬럼에는 ON DELETE CASCADE를 적용할 수 없다.
ALTER TABLE wish
    DROP INDEX uk_wish_active_member,
    DROP COLUMN active_member_id,
    ADD COLUMN active_member_id BIGINT GENERATED ALWAYS AS
        (CASE WHEN status = 'ACTIVE' THEN member_id END) VIRTUAL,
    ADD UNIQUE INDEX uk_wish_active_member (active_member_id),
    ADD CONSTRAINT fk_wish_member
        FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE;

ALTER TABLE stone
    ADD CONSTRAINT fk_stone_member
        FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE;

ALTER TABLE daily_fortune
    ADD CONSTRAINT fk_daily_fortune_member
        FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE;

ALTER TABLE mission_record
    ADD CONSTRAINT fk_mission_record_daily_mission
        FOREIGN KEY (daily_mission_id) REFERENCES daily_mission (id) ON DELETE CASCADE;

ALTER TABLE daily_mission
    ADD CONSTRAINT fk_daily_mission_member
        FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE;
