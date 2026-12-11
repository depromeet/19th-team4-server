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
