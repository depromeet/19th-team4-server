package com.moun.app.api.fortune.service

import com.moun.app.api.fortune.config.FortuneProperties
import com.moun.app.api.saju.calculation.SajuCalculation
import com.moun.app.api.saju.profile.service.SajuProfileReader
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.fortune.entity.DailyFortune
import com.moun.app.domain.fortune.repository.DailyFortuneRepository
import com.moun.app.domain.saju.calculation.ganji.FourPillars
import com.moun.app.domain.saju.calculation.ganji.Pillar
import org.hibernate.exception.ConstraintViolationException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDate

@Service
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class DailyFortuneService(
    private val repository: DailyFortuneRepository,
    private val profileReader: SajuProfileReader,
    private val calculation: SajuCalculation,
    private val businessDay: BusinessDay,
    private val properties: FortuneProperties,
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
        find(memberId, fortuneDate)?.let { return it }

        val profilePillars = profileReader.requireByMemberId(memberId).calculation.pillars
        val pillars = FourPillars(
            Pillar(profilePillars.year.stem, profilePillars.year.branch),
            Pillar(profilePillars.month.stem, profilePillars.month.branch),
            Pillar(profilePillars.day.stem, profilePillars.day.branch),
            profilePillars.hour?.let { Pillar(it.stem, it.branch) },
        )
        val daily = calculation.daily(pillars, fortuneDate, properties.generationTimeout)
        val fortune = DailyFortune(
            memberId = memberId,
            fortuneDate = fortuneDate,
            dayGanji = daily.flow.dayPillar.toString(),
            timeScores = daily.flow.timeScores,
            text = daily.text,
            calculationEngine = daily.engine,
        )

        return try {
            checkNotNull(write.execute { repository.saveAndFlush(fortune).toView() })
        } catch (e: DataIntegrityViolationException) {
            val constraint = e.hibernateConstraintName()?.substringAfterLast('.')
            if (constraint != MEMBER_DATE_CONSTRAINT) throw e
            find(memberId, fortuneDate) ?: throw e
        }
    }

    private fun find(memberId: Long, fortuneDate: LocalDate): DailyFortuneView? =
        read.execute { repository.findByMemberIdAndFortuneDate(memberId, fortuneDate)?.toView() }

    private fun DailyFortune.toView() = DailyFortuneView(fortuneDate, Pillar.parse(dayGanji), timeScores, text)

    private fun Throwable.hibernateConstraintName(): String? =
        generateSequence(this) { it.cause }.filterIsInstance<ConstraintViolationException>().firstOrNull()?.constraintName

    private companion object {
        const val MEMBER_DATE_CONSTRAINT = "uk_daily_fortune_member_date"
    }
}
