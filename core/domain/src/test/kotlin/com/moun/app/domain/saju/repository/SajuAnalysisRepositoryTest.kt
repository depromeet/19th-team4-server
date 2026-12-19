package com.moun.app.domain.saju.repository

import com.moun.app.domain.saju.entity.AnalysisStatus
import com.moun.app.domain.saju.entity.ResultFormat
import com.moun.app.domain.saju.entity.SajuAnalysis
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender
import com.moun.app.domain.saju.input.SajuInputSnapshot
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.dao.DataIntegrityViolationException
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNull

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportTestcontainers(MySqlTestContainer::class)
class SajuAnalysisRepositoryTest {
    @Autowired
    lateinit var repository: SajuAnalysisRepository

    @Test
    fun `요청 키로 찾으면 입력 스냅샷이 그대로 돌아온다`() {
        save()

        val found = repository.findByRequestKey(KEY)!!

        assertEquals(SNAPSHOT, found.inputSnapshot)
        assertEquals(ConcernCategory.CAREER, found.concernCategory)
        assertEquals(AnalysisStatus.PENDING, found.status)
        assertEquals(1, found.attempt)
        assertNull(found.memberId)
        assertNull(found.result)
        assertNull(repository.findByRequestKey(OTHER_KEY))
    }

    @Test
    fun `같은 요청 키는 두 번 저장할 수 없다`() {
        save()

        assertThrows<DataIntegrityViolationException> { save() }
    }

    @Test
    fun `최신 실행이면 결과를 저장하고 끝낸다`() {
        val analysis = save()

        assertEquals(1, repository.complete(analysis.id, 1, RESULT, LATER))

        val completed = repository.findByRequestKey(KEY)!!
        assertEquals(AnalysisStatus.COMPLETED, completed.status)
        assertEquals(RESULT_VALUE, completed.result!!.filterNot(Char::isWhitespace))
        assertEquals(LATER, completed.completedAt)
        assertEquals(ResultFormat.LLM_V1, completed.resultFormat)
    }

    @Test
    fun `결과와 함께 결과 형식을 저장한다`() {
        val analysis = save()
        assertEquals(ResultFormat.LLM_V1, analysis.resultFormat)

        assertEquals(1, repository.complete(analysis.id, 1, RESULT, LATER, ResultFormat.ENGINE_V2))

        assertEquals(ResultFormat.ENGINE_V2, repository.findByRequestKey(KEY)!!.resultFormat)
    }

    @Test
    fun `실행 번호가 다르거나 PENDING이 아니면 끝내지 않는다`() {
        val analysis = save()

        assertEquals(0, repository.complete(analysis.id, 2, RESULT, LATER))
        assertEquals(0, repository.fail(analysis.id, 2, LATER))

        repository.fail(analysis.id, 1, LATER)
        assertEquals(0, repository.complete(analysis.id, 1, RESULT, LATER))
        assertEquals(AnalysisStatus.FAILED, repository.findByRequestKey(KEY)!!.status)
    }

    @Test
    fun `실패한 분석은 다음 번호로 다시 시작한다`() {
        val analysis = save()
        repository.fail(analysis.id, 1, LATER)

        assertEquals(1, repository.restart(KEY, RESTARTED_AT, staleBefore = STARTED_AT))

        val restarted = repository.findByRequestKey(KEY)!!
        assertEquals(AnalysisStatus.PENDING, restarted.status)
        assertEquals(2, restarted.attempt)
        assertEquals(RESTARTED_AT, restarted.startedAt)
        assertNull(restarted.completedAt)
    }

    @Test
    fun `오래된 PENDING은 다시 시작하고 늦게 끝난 이전 실행은 무시한다`() {
        val analysis = save()

        assertEquals(1, repository.restart(KEY, RESTARTED_AT, staleBefore = STARTED_AT.plusSeconds(1)))

        assertEquals(0, repository.fail(analysis.id, 1, LATER))
        assertEquals(1, repository.complete(analysis.id, 2, RESULT, LATER))
        assertEquals(AnalysisStatus.COMPLETED, repository.findByRequestKey(KEY)!!.status)
    }

    @Test
    fun `막 시작한 PENDING과 끝난 분석은 다시 시작하지 않는다`() {
        val analysis = save()

        assertEquals(0, repository.restart(KEY, RESTARTED_AT, staleBefore = STARTED_AT))

        repository.complete(analysis.id, 1, RESULT, LATER)
        assertEquals(0, repository.restart(KEY, RESTARTED_AT, staleBefore = RESTARTED_AT))
    }

    @Test
    fun `같은 분석을 두 번 다시 시작하면 두 번째는 0행이다`() {
        val analysis = save()
        repository.fail(analysis.id, 1, LATER)

        assertEquals(1, repository.restart(KEY, RESTARTED_AT, staleBefore = STARTED_AT))
        assertEquals(0, repository.restart(KEY, RESTARTED_AT, staleBefore = STARTED_AT))
        assertEquals(2, repository.findByRequestKey(KEY)!!.attempt)
    }

    private fun save(): SajuAnalysis =
        repository.saveAndFlush(SajuAnalysis(KEY, ConcernCategory.CAREER, 2027, SNAPSHOT, STARTED_AT))

    companion object {
        private const val KEY = "3f2b6a1e-8c4d-4b7a-9e2f-1a2b3c4d5e6f"
        private const val OTHER_KEY = "00000000-0000-4000-8000-000000000000"
        private const val RESULT = """{"calculation": {"dayMaster": "GAP"}}"""
        private const val RESULT_VALUE = """{"calculation":{"dayMaster":"GAP"}}"""
        private val SNAPSHOT = SajuInputSnapshot("김하늘", Gender.FEMALE, "2001-01-18", CalendarType.LUNAR, false, "21:05")
        private val STARTED_AT = LocalDateTime.of(2026, 12, 11, 12, 0)
        private val LATER = STARTED_AT.plusSeconds(10)
        private val RESTARTED_AT = STARTED_AT.plusSeconds(61)
    }
}
