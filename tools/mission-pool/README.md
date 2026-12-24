# 미션 풀 작성

Python 3 표준 라이브러리로 동작한다. 프로젝트 루트에서 실행한다.
`frames.tsv`는 행동 틀 40개와 후보를 검토하기 위한 예시 문장을 담는다.
운영 후 묶음으로 추가할 때는 기존 풀과 신규 자리를 함께 검토하고 build에 `--existing-codes 운영코드목록.txt`를 추가한다. 이 파일은 새 코드만 INSERT하므로 기존 코드를 덮어쓰지 않는다.
색 미션은 해당 색의 실물·사진·색상표가 없는 상황에서도 수행하도록 색 이름, 심상, 손동작, 휴대폰 기본 텍스트 입력으로 구성한다. 이모지는 문구와 힌트에서 제외한다.

현재 시드는 2026년 12월 24일 검수한 150개 선정안으로 만들었다. 아래 절차는 새 후보를 만들고 선정할 때 사용한다.

1. `python3 tools/mission-pool/pool.py prompts /tmp/mission-prompts`로 150개 자리를 15개 지시문으로 펼친다. 시범 호출은 별도 폴더에 `--batch-size 3`으로 펼친 뒤 한 지시문만 작업 폴더에 복사한다.
2. `python3 tools/mission-pool/pool.py generate /tmp/mission-prompts /tmp/mission-review 모델명 모델실행파일 [인자 ...]`로 후보를 받는다. 실행파일은 stdin으로 JSON 지시문 하나를 받고 stdout으로 코드별 후보 배열 JSON을 반환한다. 모델과 인증은 실행파일에서 설정한다. 작업 폴더에 프롬프트, 모델명, 원본 응답, 재작성 근거가 남으므로 비밀값을 명령 인자에 넣지 않는다. 후보 세 개가 모두 탈락하거나 누락·중복 등으로 형식이 맞지 않는 자리만 최대 두 번 다시 요청한다. 같은 명령을 다시 실행하면 저장한 응답을 재사용하고 미완료 자리부터 이어 간다. 외부에서 직접 받은 응답도 JSON 파일로 모아 다음 단계에서 사용할 수 있다.
3. `python3 tools/mission-pool/pool.py inspect /tmp/mission-review/responses /tmp/mission-review/report.json`으로 각 후보의 탈락 사유를 확인한다. 후보 셋을 함께 읽고, 행동이 겹치거나 다른 행동으로 바뀐 자리, 흔하지 않은 물건, 힌트와 본문의 불일치, 부자연스러운 말씨를 검토한다. 모든 자리에 대해 선정을 마치면 JSON 객체에 코드별로 `{"index": 0, "reason": "고른 까닭", "sha256": "검수표에서 선택한 후보의 sha256 값"}`을 기록한다. 번호는 0부터 시작한다.
   해시는 검수한 report.json에서 그대로 복사한다. build는 코드와 후보 내용으로 해시를 다시 계산한다. 해시가 없거나 다르면 출력을 중단한다. 예전 선정 파일은 검수 당시 원문과 대조한 뒤 해시를 추가한다. 변경된 응답에서 해시만 새로 복사해 승인을 대체하지 않는다.
4. `python3 tools/mission-pool/pool.py build /tmp/mission-review/responses /tmp/mission-review/choices.json /tmp/mission-review/seed.sql`로 선택한 후보를 검증하고 시드를 출력한다. 기운별로 30개를 읽고 사람이 승인한 결과를 제품의 `core/business/src/main/resources/missions/mission-pool-seed.sql`에 반영한다.
5. 사주 이유 틀은 같은 명령의 하위 명령 앞에 `--reasons`를 붙이고 별도 폴더에서 진행한다. 후보의 필드는 `text` 하나이고, build는 서버가 읽는 `saju-reason-templates.yml` 형식을 만든다.

검토 중 예시를 재생성할 때는 `python3 tools/mission-pool/pool.py draft /tmp/mission-draft.sql`을 쓴다. draft는 모델 호출 및 후보 선정을 건너뛴다.

## 서버 전환

`MISSION_POOL_ENABLED=false`가 기본값이다. 서버는 기존 개운법 생성·상세 응답을 제공한다. 마이그레이션은 기존 배정, 미션돌, 실천 기록을 유지한다.
초기 시드는 Flyway 밖에서 MySQL 8.4에 한 번 적재한다. 테스트에서 SQL을 두 번 적용하고 각 오행의 활성 미션 30개와 실제 배정을 확인한다.
운영에서는 검토한 시드를 적재하고 개수를 확인한 뒤 `MISSION_POOL_ENABLED=true`로 전환한다. 이후 운영 DB에서 편집한 항목을 보존하려면 전체 시드를 반복 적용하지 않는다.
GitHub의 Settings → Environments → production → Environment variables에서 `MISSION_POOL_ENABLED`를 설정하고 main에서 `deploy` 워크플로를 수동 실행한다. 값을 비우거나 삭제하면 다음 배포에서 `false`가 적용된다.

## 장애 시 복구

1. production의 `MISSION_POOL_ENABLED`를 `false`로 바꾼다.
2. main에서 deploy를 실행하고 SHA 입력란에 **현재 배포된 미션 풀 지원 이미지의 커밋 SHA**를 넣어 같은 이미지를 재배포한다. 변수만 변경하면 실행 중인 컨테이너에는 적용되지 않는다.
3. 기존 당일 배정 ID와 사주 설명이 유지되고 상세의 `wishReason`이 문자열로 반환되는지 확인한다. 비어 있던 소원 설명은 기존 LLM 경로로 생성하므로 모델 인증과 호출 상태도 확인한다.

풀 활성화 후에는 미션 풀 도입 전 이미지로 복귀하지 않는다. 해당 버전은 소원 설명이 없는 당일 배정을 읽지 못한다. 시드와 배정 데이터를 삭제하거나 마이그레이션을 되돌리지 않는다.

## 운영 중 문구 수정

새 배정은 배정 시점의 미션 내용과 작성 힌트를 저장한다. 기존 배정에는 마이그레이션 시점의 내용을 채운다. 이후 카탈로그를 수정해도 이미 배정된 홈 요약, 상세와 돌 실천 기록은 그대로 유지된다. 직접 SQL로 수정할 때는 DB가 `updated_at`을 자동 갱신하므로 해당 값을 수동으로 지정하지 않는다.
