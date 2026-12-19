-- 주춧돌도 일간에 따라 이미지 에셋 번호를 갖는다. 미션돌과 번호는 따로다.
-- 이미 만든 주춧돌은 일간을 저장해 두지 않아 번호를 채우지 않는다. NULL이면 응답의 이미지도 null이다
ALTER TABLE stone
    DROP CHECK chk_stone_asset_no;

ALTER TABLE stone
    ADD CONSTRAINT chk_stone_asset_no CHECK (asset_no IS NULL OR asset_no >= 1);
