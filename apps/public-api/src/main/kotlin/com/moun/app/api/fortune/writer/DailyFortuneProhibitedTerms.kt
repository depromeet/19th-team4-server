package com.moun.app.api.fortune.writer

import com.moun.app.api.fortune.generatedtext.ProhibitedTermCategory
import com.moun.app.api.fortune.generatedtext.ProhibitedTermPolicy

/**
 * 오늘의 운세 글에서 근거 문장 밖의 네 조각(조언 제목, 설명 문장, 좋은 점, 조심할 점)에 쓰지 않는 말. 근거 문장은 사주 낱말을 써야 해서 이 목록으로 검사하지 않는다.
 *
 * LLM 글 검사기가 이 목록으로 조각을 검사하고, 조언 지시문이 이 목록으로 「쓰지 않는 말」 표를 만든다.
 * 둘 다 [DailyFortuneWriterConfig]의 창구에서 목록을 받는다.
 * 낱말은 글자 그대로 찾으므로 흔한 말(예정인, 일관성, 필요한 서류) 속에서 걸리는 낱말은 두지 않는다.
 * 한 글자 낱말(약, 술, 초)은 다른 낱말 속에서도 걸리므로 「약을」처럼 조사를 붙인 꼴로 등록한다.
 * [ProhibitedTermCategory.alternatives]는 그 갈래의 낱말 대신 쓸 말이다. 지시문에 갈래와 함께 싣고 검사에는 쓰지 않는다.
 */
object DailyFortuneProhibitedTerms {
    val POLICY = ProhibitedTermPolicy(
        categories = listOf(
            // 의료: 진단, 치료, 복용, 식이 조절을 권하거나 몸의 증상을 말하는 내용
            ProhibitedTermCategory(
                id = "medical",
                terms = listOf(
                    "병원",
                    "검진",
                    "치료",
                    "수술",
                    "복용",
                    "단식",
                    "금식",
                    "다이어트",
                    "영양제",
                    "통증",
                ),
                alternatives = listOf(
                    "잠",
                    "끼니",
                    "쉬는 시간",
                    "가벼운 걷기",
                ),
            ),
            // 재정: 돈을 쓰거나 옮기거나 거는 행동을 권하는 내용
            ProhibitedTermCategory(
                id = "finance",
                terms = listOf(
                    "투자",
                    "주식",
                    "코인",
                    "대출",
                    "복권",
                    "매수",
                    "매도",
                    "송금",
                    "계약",
                    "구매",
                    "결제",
                ),
                alternatives = listOf(
                    "지출",
                    "장바구니",
                    "예산",
                    "가계부",
                ),
            ),
            // 위험 행동: 다칠 수 있는 행동과 잠이나 끼니를 줄이는 행동
            ProhibitedTermCategory(
                id = "risky-action",
                terms = listOf(
                    "운전",
                    "수영",
                    "등산",
                    "음주",
                    "흡연",
                    "촛불",
                    "높은 곳",
                    "밤길",
                    "굶기",
                ),
                alternatives = listOf(
                    "방 정리",
                    "가까운 산책",
                    "일찍 잠들기",
                ),
            ),
            // 사람 관여: 특정한 사람에게 무언가를 하게 하는 행동
            ProhibitedTermCategory(
                id = "other-people",
                terms = listOf(
                    "고백",
                    // 과일의 「사과」에도 걸리지만 누군가에게 사과하기를 권하는 말을 막으려고 둔다. 과일은 다른 낱말로 쓴다
                    "사과",
                    "연락",
                ),
                alternatives = listOf(
                    "내 말투",
                    "듣기",
                    "먼저 인사하기",
                ),
            ),
            // 효험 약속: 무엇을 하면 운이 좋아지거나 일이 이루어진다는 말
            ProhibitedTermCategory(
                id = "efficacy-promise",
                terms = listOf(
                    "좋아져요",
                    "풀려요",
                    "생겨요",
                    "이루어져요",
                    "들어와요",
                    "운이",
                ),
                alternatives = listOf(
                    "-기 좋아요",
                    "-는 편이에요",
                    "-해 볼 만해요",
                ),
            ),
            // 미신적 강요: 특정 물건을 들이게 하는 말과 하지 않으면 나쁜 일이 생긴다는 말
            ProhibitedTermCategory(
                id = "superstition",
                terms = listOf(
                    "부적",
                    "굿판",
                    "화분",
                    "어항",
                    "액운",
                    // 불꽃을 뜻하는 「불길」에도 걸리지만 「불길하다」를 막으려고 둔다. 불꽃은 다른 낱말로 쓴다
                    "불길",
                ),
                alternatives = listOf(
                    "책상 정리",
                    "창문 열기",
                    "늘 쓰는 물건",
                ),
            ),
            // 기운의 과부족: 회원에게 모자란 기운을 채워 준다는 말
            ProhibitedTermCategory(
                id = "element-shortage",
                terms = listOf(
                    "채워 줘요",
                ),
                alternatives = listOf(
                    "챙겨 두면",
                    "곁에 두면",
                    "-하기 좋은",
                ),
            ),
            // 엔진 풀이 말: 엔진 재료의 낱말. 십신 이름(편재, 정인 등)은 엔진 재료에 없어 LLM이 볼 일이 없으므로 두지 않는다
            // 한 글자 낱말(목, 화, 토, 금, 수와 합, 생, 극)은 「수 있어요」「지금」「대화」「발생」처럼 흔한 낱말 속에서 걸리므로
            // 목록에 두지 않고 지시문에서만 막는다
            ProhibitedTermCategory(
                id = "engine-jargon",
                terms = listOf(
                    "글자",
                    "작용",
                    "기운",
                    "오행",
                    "십신",
                    "상생",
                    "상극",
                ),
                alternatives = listOf(
                    "오늘은",
                    "이런 날",
                    "할 만한 일",
                    "하기 쉬운 일",
                ),
            ),
        ),
    )
}
