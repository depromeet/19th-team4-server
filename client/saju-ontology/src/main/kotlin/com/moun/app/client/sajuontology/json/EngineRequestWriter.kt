package com.moun.app.client.sajuontology.json

import com.moun.app.client.sajuontology.EngineBirth
import com.moun.app.client.sajuontology.EngineCalendar
import com.moun.app.client.sajuontology.EngineReportRequest
import com.moun.app.client.sajuontology.EngineTodayRequest
import tools.jackson.databind.node.ObjectNode
import java.time.format.DateTimeFormatter

/**
 * `POST /v1/evaluate` 요청 봉투를 만든다. 칸 이름은 엔진 계약 그대로(snake_case)다.
 * 엔진은 모르는 칸과 null을 거절하므로 값이 없는 칸은 싣지 않는다.
 */
internal object EngineRequestWriter {
    /** 칸 이름이 바뀌면 엔진이 major를 올리므로 major를 고정해 부른다 */
    const val REPORT_QUESTION = "saju.report@2"
    const val TODAY_QUESTION = "saju.today@1"
    const val PROFILE = "balanced-kr.v1"

    /** 한 사람만 보므로 별칭을 고정한다. 회원 ID나 요청 키를 넣지 않는다 */
    private const val SUBJECT_ID = "me"

    /** 출생지를 받지 않아 한국으로 고정한다 */
    private const val SEOUL = "Asia/Seoul"
    private const val TIME_UNKNOWN = "unknown"
    private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")

    fun report(request: EngineReportRequest, serviceStandard: Boolean): ObjectNode =
        envelope(REPORT_QUESTION, request.birth, request.concernField, serviceStandard).also { root ->
            root.putObject("time_scope").put("kind", "range").put("unit", "saju_year").put("year", request.year)
            moveLast(root)
        }

    fun today(request: EngineTodayRequest, serviceStandard: Boolean): ObjectNode =
        envelope(TODAY_QUESTION, request.birth, request.concernField, serviceStandard).also { root ->
            root.putObject("time_scope").put("kind", "day").put("date", request.date.toString())
            moveLast(root)
        }

    private fun envelope(question: String, birth: EngineBirth, concernField: String, serviceStandard: Boolean): ObjectNode {
        val root = EngineJson.mapper.createObjectNode()
        root.put("question", question)
        root.put("profile", PROFILE)
        root.putArray("subjects").addObject().apply {
            put("id", SUBJECT_ID)
            set("birth", birth(birth))
        }
        root.putObject("input").put("concern_category", concernField)
        // 켜면 입력 읽기로 갈리는 판단을 서비스 기준 하나로 좁힌다. 끄면 칸을 아예 싣지 않는다
        if (serviceStandard) root.putObject("options").put("service_standard", true)
        return root
    }

    private fun birth(birth: EngineBirth): ObjectNode = EngineJson.mapper.createObjectNode().apply {
        put("calendar", birth.calendar.name.lowercase())
        put("date", birth.date)
        put("time", birth.time?.format(TIME_FORMAT) ?: TIME_UNKNOWN)
        putObject("place").put("timezone", SEOUL)
        put("sex", birth.sex.name.lowercase())
        // 윤달은 음력일 때만 뜻이 있다. 절입 쪽(jeolip_side)은 서비스 기준 읽기로 갈음해 싣지 않는다
        if (birth.calendar == EngineCalendar.LUNAR) put("leap_month", birth.leapMonth)
    }

    /** 사람이 읽기 쉽게 time_scope를 input 앞에 둔다. 엔진은 칸 차례를 보지 않는다 */
    private fun moveLast(root: ObjectNode) {
        listOf("input", "options").forEach { name -> root.remove(name)?.let { root.set(name, it) } }
    }
}
