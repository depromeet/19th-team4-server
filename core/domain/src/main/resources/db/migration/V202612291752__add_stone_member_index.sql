-- 탈퇴할 때 회원 ID로 돌을 지운다. 인덱스가 없으면 돌 전체를 읽으면서 다른 회원의 돌까지 잠근다
ALTER TABLE stone
    ADD INDEX idx_stone_member (member_id);
