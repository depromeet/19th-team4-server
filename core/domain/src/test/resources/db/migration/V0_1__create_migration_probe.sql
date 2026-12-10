-- 테스트 전용. Flyway 실행과 스키마 검사, Repository 등록을 확인한다(MigrationSetupTest).
-- 운영 스크립트(src/main/resources/db/migration)보다 먼저 실행되게 버전을 0으로 둔다.
CREATE TABLE migration_probe
(
    id   BIGINT      NOT NULL AUTO_INCREMENT,
    name VARCHAR(20) NOT NULL,
    PRIMARY KEY (id)
);
