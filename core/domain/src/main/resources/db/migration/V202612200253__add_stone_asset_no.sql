-- 미션돌 이미지 에셋 번호(1~N). 주춧돌 이미지는 프론트가 사주로 정해 들고 있어 서버가 번호를 두지 않는다.
-- NULL을 허용해 이전 버전 앱으로 되돌려도 돌을 만들 수 있게 한다. 지금 앱은 미션돌에 항상 값을 넣는다
ALTER TABLE stone
    ADD COLUMN asset_no INT NULL AFTER element;

-- 기존 미션돌은 출시 전 데이터라 ID로 채운다. 같은 소원 안에서는 ID 차이가 100의 배수가 아니면 겹치지 않는다
UPDATE stone
SET asset_no = MOD(id - 1, 100) + 1
WHERE type = 'MISSION';

-- 상한은 두지 않는다. 이미지 수는 설정값이라 늘어날 수 있다
ALTER TABLE stone
    ADD CONSTRAINT chk_stone_asset_no CHECK (
        asset_no IS NULL OR (type = 'MISSION' AND asset_no >= 1)
    );
