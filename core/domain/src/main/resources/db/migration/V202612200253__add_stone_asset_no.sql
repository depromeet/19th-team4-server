-- 돌 이미지 에셋 번호(1부터). 여기서는 미션돌만 번호를 갖고, 주춧돌 번호는 V202612200400에서 허용한다.
-- NULL을 허용해 이전 버전 앱으로 되돌려도 돌을 만들 수 있게 한다. 고를 이미지가 없을 때도 NULL이다
ALTER TABLE stone
    ADD COLUMN asset_no INT NULL AFTER element;

-- 기존 미션돌은 출시 전 데이터라 ID로 채운다. 같은 소원 안에서는 ID 차이가 100의 배수가 아니면 겹치지 않는다
UPDATE stone
SET asset_no = MOD(id - 1, 100) + 1
WHERE type = 'MISSION';

-- 상한은 두지 않는다. 있는 번호만 받는 검사는 V202612200440에서 stone_asset 외래 키로 한다
ALTER TABLE stone
    ADD CONSTRAINT chk_stone_asset_no CHECK (
        asset_no IS NULL OR (type = 'MISSION' AND asset_no >= 1)
    );
