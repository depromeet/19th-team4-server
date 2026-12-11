# 19th-team4-server

디프만 19기 4팀 서버 저장소입니다.

## 오늘의 운세

`GET /fortunes/today`는 Bearer Access Token이 필요합니다. 서울 기준 날짜의 운세를 반환하며, 그날 처음 요청하면 운세를 생성합니다.

```json
{
  "status": 200,
  "data": {
    "fortuneDate": "2027-03-01",
    "dayPillar": "기묘",
    "timeScores": { "아침": 70, "낮": 55, "저녁": 80, "밤": 40 },
    "headline": "차분히 주변을 정리하기 좋은 날이에요.",
    "adviceTitle": "작은 정리부터 시작하세요",
    "adviceBody": "밀린 일 중 가볍게 끝낼 수 있는 것부터 해 보세요.",
    "goodPoint": "동료에게 도움을 받기 좋아요.",
    "cautionPoint": "서둘러 일정을 바꾸지 마세요.",
    "luckyItem": "수첩",
    "luckyColor": "파란색",
    "luckyDirection": "동쪽"
  }
}
```

- 서버는 일진을 달력으로 계산합니다. LLM은 사주 계산 값과 일진을 바탕으로 네 시간대의 0~100 점수와 운세 문장을 만듭니다. 계산 버전은 `daily_fortune.calculation_engine`에 기록합니다.
- 생성 제한은 `fortune.generation-timeout`의 기본값인 15초입니다. 생성과 응답 검사에 실패하면 `500 INTERNAL_ERROR`를 반환하며 다음 요청에서 다시 생성합니다. 사주 프로필이 없으면 `404 SAJU_PROFILE_NOT_FOUND`를 반환합니다.
- 생성 중에는 DB 트랜잭션을 열어 두지 않습니다. 동시에 생성되면 회원과 날짜의 유일성 제약으로 한 건만 저장되며, 저장 경쟁에서 진 요청은 새 트랜잭션으로 먼저 커밋된 운세를 읽습니다.
- 개운법은 `DailyFortuneService.getOrCreate(memberId, fortuneDate)`에 자신이 정한 날짜를 넘깁니다. 운세 저장은 호출자의 트랜잭션과 독립적으로 커밋됩니다.

## 오늘의 개운법 (#38)

- 홈은 `DailyMissionService.getOrAssignSummary(memberId, missionDate)`로 최신 회차를 조회하거나 배정한다. 이 경로에서는 운세와 설명을 생성하지 않는다.
- 상세는 `GET /daily-missions/today`로 조회한다. `POST /daily-missions/{id}/redraw`는 같은 첫 회차 ID로 재시도하면 이미 배정된 두 번째 회차를 반환한다. 설명 생성에 실패하면 배정은 남으므로 상세를 다시 열거나 같은 요청을 재시도하면 된다.
- `POST /daily-missions/{id}/complete`는 선택 입력 `record`를 받고 미션돌을 반환한다. 완료 상태, 실천 기록, 미션돌 생성과 조회는 같은 트랜잭션에 참여한다.

### 사주·소원·운세·돌 연동

- 홈에서 처음 배정할 때 LLM은 진행 중인 소원의 주춧돌 오행을 바탕으로 이름, 실천 안내, 소요 시간과 추천 시간대를 만든다. 생성한 개운법과 배정을 함께 저장하고, 같은 날 다시 조회하면 저장된 배정을 사용한다. 일러스트 URL은 null이다. 진행 중인 소원이 없으면 `WISH_NOT_FOUND`를 반환한다.
- 개운법 상세는 배정 날짜의 운세에서 일진, 시간대별 점수와 요약을 가져와 설명을 생성한다.
- 돌은 `domain.mission.event.DailyMissionCompleted(dailyMissionId, wishId, memberId, element, date)`를 동기 `@EventListener`로 받아 `RECEIVED` 미션돌을 저장한다. 이벤트의 `element`는 주춧돌과 같은 `FiveElement.name`이다. `stone.daily_mission_id` 유일성 제약을 사용하고 리스너는 완료 트랜잭션에 참여한다. `api.composition`은 같은 트랜잭션에서 `StoneMissionService.getByDailyMissionId(dailyMissionId, memberId)`를 호출한다. 조회는 완료 트랜잭션에 참여해야 하며, 결과 조회가 실패하면 완료도 롤백된다. 돌 상세는 `DailyMissionQueryService.getRecord(dailyMissionId, memberId)`의 개운법 이름과 선택 기록을 사용한다.
- 다시 뽑기는 하루 한 번 가능하다. 직전 7일에 배정된 제목(교체된 개운법 포함)과 오늘의 기존 제목을 제외한다. 최근 제외 기간은 `mission.recent-exclude-days`로 설정한다. LLM은 중복 제목을 최대 세 번까지 시도하며 생성 실패, 형식 오류, 중복 재시도 소진은 `INTERNAL_ERROR`로 처리한다. 배정 생성과 상세 설명은 각각 `fortune.generation-timeout`(기본 15초)을 적용한다.
