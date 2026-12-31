-- 탈퇴한 시각. 탈퇴해도 회원 행은 남기고 이 값만 채운다
ALTER TABLE member
    ADD COLUMN withdrawn_at DATETIME(6) NULL;
