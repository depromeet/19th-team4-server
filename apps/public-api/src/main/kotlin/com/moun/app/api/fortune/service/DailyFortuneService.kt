package com.moun.app.api.fortune.service

import com.moun.app.api.fortune.config.FortuneProperties
import com.moun.app.api.saju.analysis.service.FormOfAddress
import com.moun.app.api.saju.analysis.service.StoredAnalysisResult
import com.moun.app.api.saju.calculation.SajuCalculation
import com.moun.app.api.saju.engine.EngineDailyFortuneProducer
import com.moun.app.api.saju.engine.SajuEngineMode
import com.moun.app.api.saju.profile.service.SajuProfileReader
import com.moun.app.api.saju.profile.service.SajuProfileView
import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.client.sajuontology.error.EngineUnavailableException
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.fortune.entity.DailyFortune
import com.moun.app.domain.fortune.error.FortuneErrorCode
import com.moun.app.domain.fortune.repository.DailyFortuneRepository
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import com.moun.app.domain.saju.calculation.port.DailyFortuneText
import com.moun.app.domain.saju.entity.ResultFormat
import com.moun.app.support.error.DomainException
import org.hibernate.exception.ConstraintViolationException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.NullNode
import tools.jackson.module.kotlin.readValue
import java.time.LocalDate

/**
 * 하루 운세를 하루에 한 번 만들고 저장한다. 응답은 저장한 형식(result_format)대로 만든다.
 *
 * 경로는 설정([SajuEngineMode])을 따른다. 엔진 경로는 입력 스냅샷만 있으면 되므로 분석 형식과 상관없이 엔진으로 만든다.
 * LLM 경로는 LLM 분석의 기둥이 있어야 해서, 엔진 분석만 있는 회원은 llm 설정에서도 엔진으로 만든다.
 */
@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DailyFortuneService(
    private val repository: DailyFortuneRepository,
    private val profileReader: SajuProfileReader,
    private val calculation: SajuCalculation,
    private val engine: EngineDailyFortuneProducer,
    private val mode: SajuEngineMode,
    private val businessDay: BusinessDay,
    private val properties: FortuneProperties,
    private val jsonMapper: JsonMapper,
    transactionManager: PlatformTransactionManager,
) {
    private val write = TransactionTemplate(transactionManager).apply {
        propagationBehavior = TransactionDefinition.PROPAGATION_REQUIRES_NEW
    }

    private val read = TransactionTemplate(transactionManager).apply {
        propagationBehavior = TransactionDefinition.PROPAGATION_REQUIRES_NEW
        isReadOnly = true
    }

    fun today(memberId: Long): DailyFortuneView = getOrCreate(memberId, businessDay.today())

    fun getOrCreate(memberId: Long, fortuneDate: LocalDate): DailyFortuneView {
        find(memberId, fortuneDate)?.let { return toView(it) }

        val profile = profileReader.requireByMemberId(memberId)
        val stored = profile.stored
        val fortune = try {
            if (mode.mode == SajuEngineMode.Mode.ONTOLOGY || stored !is StoredAnalysisResult.Llm) {
                engineFortune(memberId, profile, fortuneDate)
            } else {
                llmFortune(memberId, stored, fortuneDate)
            }
        } catch (e: EngineUnavailableException) {
            // 그사이 다른 요청이 만들었으면 그 운세를 준다. 없으면 잠시 뒤 다시 시도하게 한다
            find(memberId, fortuneDate)?.let { return toView(it) { profile.name } }
            throw DomainException(FortuneErrorCode.FORTUNE_NOT_READY, cause = e)
        }

        val saved = try {
            checkNotNull(write.execute { repository.saveAndFlush(fortune) })
        } catch (e: DataIntegrityViolationException) {
            val constraint = e.hibernateConstraintName()?.substringAfterLast('.')
            if (constraint != MEMBER_DATE_CONSTRAINT) throw e
            find(memberId, fortuneDate) ?: throw e
        }
        return toView(saved) { profile.name }
    }

    private fun llmFortune(memberId: Long, stored: StoredAnalysisResult.Llm, fortuneDate: LocalDate): DailyFortune {
        val profilePillars = stored.result.calculation.pillars
        val pillars = FourPillars(
            Pillar(profilePillars.year.stem, profilePillars.year.branch),
            Pillar(profilePillars.month.stem, profilePillars.month.branch),
            Pillar(profilePillars.day.stem, profilePillars.day.branch),
            profilePillars.hour?.let { Pillar(it.stem, it.branch) },
        )
        val daily = calculation.daily(pillars, fortuneDate, properties.generationTimeout)
        return DailyFortune(
            memberId = memberId,
            fortuneDate = fortuneDate,
            dayGanji = daily.flow.dayPillar.toString(),
            timeScores = jsonMapper.writeValueAsString(daily.flow.timeScores),
            text = daily.text,
            calculationEngine = daily.engine,
        )
    }

    /** 엔진 원문은 이름 없이 저장하고, 호칭은 읽을 때 채운다 */
    private fun engineFortune(memberId: Long, profile: SajuProfileView, fortuneDate: LocalDate): DailyFortune {
        val produced = engine.produce(profile.input.toInput(), profile.concernCategory, fortuneDate, properties.generationTimeout)
        val today = produced.today
        val raw = jsonMapper.readTree(today.raw)
        val stored = StoredEngineToday(
            version = StoredEngineToday.Version(today.version.question, today.version.knowledgeBaseVersion),
            raw = raw,
        )
        val advice = produced.advice
        return DailyFortune(
            memberId = memberId,
            fortuneDate = fortuneDate,
            dayGanji = produced.dayPillar.toString(),
            // 시간대 점수 칸은 운세 형식과 상관없이 늘 채운다. 응답은 원문에서 다시 만든다
            timeScores = jsonMapper.writeValueAsString(raw.path("results").get("time_scores") ?: NullNode.instance),
            text = DailyFortuneText(
                headline = produced.headline,
                adviceTitle = advice.adviceTitle,
                adviceBody = advice.adviceBody,
                goodPoint = advice.goodPoint,
                cautionPoint = advice.cautionPoint,
                luckyItem = produced.luckyItem,
                luckyColor = produced.luckyColor,
                luckyDirection = produced.luckyDirection,
            ),
            calculationEngine = produced.calculationEngine,
            resultFormat = ResultFormat.ENGINE_V2,
            engineResult = jsonMapper.writeValueAsString(stored),
        )
    }

    private fun find(memberId: Long, fortuneDate: LocalDate): DailyFortune? =
        read.execute { repository.findByMemberIdAndFortuneDate(memberId, fortuneDate) }

    /** @param name 엔진 문장의 호칭을 채울 때만 부른다 */
    private fun toView(fortune: DailyFortune, name: (() -> String)? = null): DailyFortuneView = when (fortune.resultFormat) {
        ResultFormat.LLM_V1 -> DailyFortuneView(
            fortune.fortuneDate, Pillar.parse(fortune.dayGanji), ResultFormat.LLM_V1,
            jsonMapper.readValue<Map<String, Int>>(fortune.timeScores), fortune.text,
        )
        ResultFormat.ENGINE_V2 -> {
            val stored = jsonMapper.readValue(checkNotNull(fortune.engineResult), StoredEngineToday::class.java)
            val today = EngineToday.parse(jsonMapper.writeValueAsString(stored.raw))
            val text = fortune.text
            val address = if (listOfNotNull(text.headline, text.luckyItem, text.luckyColor, text.luckyDirection).any { FormOfAddress.PLACEHOLDER in it }) {
                FormOfAddress.of(name?.invoke() ?: profileReader.requireByMemberId(fortune.memberId).name)
            } else {
                ""
            }
            DailyFortuneView(
                fortuneDate = fortune.fortuneDate,
                dayPillar = Pillar.parse(fortune.dayGanji),
                resultFormat = ResultFormat.ENGINE_V2,
                timeScores = EngineTodayScreen.sixParts(today),
                text = text.copy(
                    headline = FormOfAddress.fill(text.headline, address),
                    luckyItem = FormOfAddress.fill(text.luckyItem, address),
                    luckyColor = FormOfAddress.fill(text.luckyColor, address),
                    luckyDirection = FormOfAddress.fill(text.luckyDirection, address),
                ),
                engine = EngineTodayScreen.view(today),
            )
        }
    }

    private fun Throwable.hibernateConstraintName(): String? =
        generateSequence(this) { it.cause }.filterIsInstance<ConstraintViolationException>().firstOrNull()?.constraintName

    private companion object {
        const val MEMBER_DATE_CONSTRAINT = "uk_daily_fortune_member_date"
    }
}

/**
 * ENGINE_V2 운세가 `daily_fortune.engine_result`에 저장하는 모양. 엔진 응답 원문(봉투 전체)과 판이다.
 * 원문에는 이름이 없고 응답 칸은 읽을 때 원문에서 다시 만든다.
 */
data class StoredEngineToday(
    val format: ResultFormat = ResultFormat.ENGINE_V2,
    val version: Version,
    val raw: JsonNode,
) {
    data class Version(val question: String, val knowledgeBaseVersion: String?)
}
