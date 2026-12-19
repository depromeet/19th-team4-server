package com.moun.app.api.saju.engine

import com.moun.app.api.saju.calculation.llm.Answer
import com.moun.app.api.saju.calculation.llm.withOneRetry
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.client.sajuontology.SajuEngineClient
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.SajuInput
import com.moun.app.infra.ai.LlmClient
import com.moun.app.infra.ai.LlmRequest
import com.moun.app.infra.ai.LlmTimeoutException
import com.moun.app.infra.ai.generate
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.LocalDate

/**
 * 사주 엔진의 오늘(saju.today)과 LLM 조언으로 오늘의 운세를 만든다.
 *
 * llm 설정에서도 빈이 뜬다. 엔진 분석만 있는 회원의 운세는 LLM 경로에 필요한 기둥이 없어 엔진으로 만든다.
 * 엔진 호출과 LLM 호출을 합쳐 [timeout] 안에 끝낸다. LLM이 실패하면 함께 실패로 본다(조언이 빈 하루를 저장하지 않는다).
 * 엔진 예외는 그대로 던진다. 잠시 응답하지 못한 경우를 어떻게 답할지는 부르는 쪽이 정한다.
 */
@Component
class EngineDailyFortuneProducer(
    private val client: SajuEngineClient,
    private val llmClient: LlmClient,
) {
    fun produce(input: SajuInput, concern: ConcernCategory?, date: LocalDate, timeout: Duration): EngineDailyFortune {
        val started = System.nanoTime()
        // 엔진은 오늘에 분야가 꼭 있어야 한다. 분야가 없는 예전 회원은 기본 분야로 묻는다(분야는 지니면 좋은 것의 장면만 바꾼다)
        val today = client.today(EngineRequests.today(input, date, concern ?: DEFAULT_CONCERN))
        val question = today.version.question

        val iljin = today.iljin ?: throw EngineResultException(question, "iljin", "보류")
        if (iljin.date != date) throw EngineResultException(question, "iljin.date", "요청한 날짜가 아님")
        val dayPillar = EngineVocabulary.pillar(iljin.cheongan?.character, iljin.jiji?.character)
            ?: throw EngineResultException(question, "iljin", "모르는 간지 ID")
        if (today.version.channel != EngineSajuAnalysisProducer.RELEASE_CHANNEL) {
            log.warn("사주 엔진 지식 채널이 release가 아닙니다: question={}, channel={}", question, today.version.channel)
        }

        val remaining = timeout.minusNanos(System.nanoTime() - started)
        if (remaining <= Duration.ZERO) throw LlmTimeoutException(EngineAdvicePrompt.PURPOSE, timeout)
        val user = EngineAdvicePrompt.user(today.materials)
        val advice = withOneRetry(EngineAdvicePrompt.PURPOSE, remaining) { left ->
            val answer: EngineAdviceAnswer = llmClient.generate(LlmRequest(EngineAdvicePrompt.PURPOSE, EngineAdvicePrompt.SYSTEM, user, left))
            val advice = answer.trimmed()
            if (advice.isValid()) Answer.Valid(advice) else Answer.Invalid("조언 길이")
        }

        val sentences = today.sentences
        return EngineDailyFortune(
            dayPillar = dayPillar,
            headline = sentences.text("headline"),
            luckyColor = sentences.text("good_to_carry.color"),
            luckyDirection = today.luck?.direction?.let(DIRECTIONS::get),
            luckyItem = sentences.text("good_to_carry.item"),
            advice = advice,
            today = today,
            calculationEngine = "engine:$question",
        )
    }

    private companion object {
        val DEFAULT_CONCERN = ConcernCategory.CAREER

        /** 행운 방향 칸은 방위 이름만 쓴다. 엔진 문장(「북쪽 · 물 기운의 방위」)은 화면 칸보다 길다 */
        val DIRECTIONS = mapOf(
            "east" to "동쪽",
            "south" to "남쪽",
            "west" to "서쪽",
            "north" to "북쪽",
            "center" to "가운데",
        )

        val log = LoggerFactory.getLogger(EngineDailyFortuneProducer::class.java)
    }
}

/**
 * 엔진으로 만든 오늘의 운세.
 *
 * 엔진 문장은 확정된 장만 오고 초고면 null이다. null을 빈 문자열로 채우지 않는다.
 *
 * @property headline 한 줄 운세(엔진 문장 headline)
 * @property luckyColor 행운 색(엔진 문장 good_to_carry.color)
 * @property luckyDirection 행운 방향. 엔진 방위 ID를 방위 이름으로 옮긴다. 모르는 방위면 null이다
 * @property luckyItem 지니면 좋은 것(엔진 문장 good_to_carry.item)
 * @property today 엔진 응답. 원문을 저장한다
 * @property calculationEngine 실제 실행한 질문 유형과 판(예: `engine:saju.today@1.1.0`)
 */
data class EngineDailyFortune(
    val dayPillar: Pillar,
    val headline: String?,
    val luckyColor: String?,
    val luckyDirection: String?,
    val luckyItem: String?,
    val advice: EngineAdvice,
    val today: EngineToday,
    val calculationEngine: String,
)
