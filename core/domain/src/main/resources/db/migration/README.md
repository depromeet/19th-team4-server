# 마이그레이션 스크립트

앱이 뜰 때 Flyway가 이 폴더의 스크립트 중 아직 실행하지 않은 것을 버전 순서대로 실행한다.
그다음 Hibernate가 Entity와 테이블이 맞는지 검사한다(`ddl-auto: validate`). 맞지 않으면 앱이 뜨지 않는다.
테스트(Testcontainers MySQL)도 같은 스크립트로 스키마를 만든다.

## 파일 이름

```
V{작성 시각 yyyyMMddHHmm}__{설명}.sql
V202612101430__create_member_table.sql
```

- 버전은 스크립트를 만든 시각(분 단위)이다. 브랜치마다 순번을 따로 매기면 같은 날 두 브랜치가 같은 버전을 골라
  `Found more than one migration with version`으로 앱이 뜨지 않는다. 시각을 쓰면 같은 분에 만들지 않는 한 겹치지 않는다.
- 혹시 겹쳐도 PR CI는 main과 합친 결과로 테스트하므로 머지 전에 실패로 드러난다. 그때는 늦게 머지하는 쪽이 시각을 바꾼다.
- 설명은 영어 소문자와 `_`로 쓴다. 밑줄은 버전 뒤에 두 개(`__`)다.
- 먼저 만든 브랜치가 늦게 머지되면 이미 실행한 버전보다 낮은 스크립트가 들어온다.
  `spring.flyway.out-of-order: true`라 그래도 실행된다. 그러니 한 스크립트가 다른 브랜치의 스크립트에 기대지 않게 쓴다.

## 규칙

- **실행한 스크립트는 고치지 않는다.** Flyway가 체크섬을 비교해서 다르면 앱이 뜨지 않는다. 바꿀 내용은 새 스크립트로 추가한다.
- 스크립트를 추가하면 같은 PR에서 Entity도 맞춘다. Repository 테스트(`@DataJpaTest`)가 스키마 검사를 같이 한다.
- Flyway `clean`(DB 전체 삭제)은 쓰지 않는다. 기본값이 꺼짐이다.

## 로컬 DB

Flyway는 `flyway_schema_history` 없이 테이블이 이미 있는 스키마에서는 실행을 거부하고, 앱이 뜨지 않는다.

```
FlywayException: Found non-empty schema(s) `moun` but no schema history table.
```

로컬 `moun` 스키마에 손으로 만든 테이블이 있으면(예: Flyway를 붙이기 전에 #9를 띄우려고 만든 테이블) 스키마를 지우고 다시 만든 뒤 앱을 띄운다.

```sql
DROP DATABASE moun;
CREATE DATABASE moun;
```

`baseline-on-migrate`는 켜지 않는다. 테이블이 있는 스키마에서 스크립트를 건너뛰어 스키마가 어긋난 것을 가리고,
local에만 켜도 이어서 실행되는 `CREATE TABLE`이 이미 있는 테이블 때문에 실패한다.
