package com.moun.app.api

import com.moun.app.api.saju.calculation.SajuCalculation
import com.moun.app.domain.common.config.JpaConfig
import com.moun.app.domain.common.time.BusinessDay
import com.moun.app.domain.saju.calculation.port.DailyFlowCalculator
import com.moun.app.domain.saju.calculation.port.FlowScoreCalculator
import com.moun.app.domain.saju.calculation.port.PillarCalculator
import com.moun.app.infra.ai.LlmClient
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.context.ApplicationContext
import java.time.Clock
import javax.sql.DataSource
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest
@ImportTestcontainers(MySqlTestContainer::class)
class PublicApiApplicationTest {

    @Autowired
    lateinit var context: ApplicationContext

    @Autowired
    lateinit var dataSource: DataSource

    @Test
    fun `애플리케이션 컨텍스트가 뜬다`() {
    }

    @Test
    fun `앱이 뜰 때 Flyway가 실행되어 실행 기록 테이블을 만든다`() {
        val exists = dataSource.connection.use { connection ->
            connection.metaData.getTables(connection.catalog, null, "flyway_schema_history", null).use { it.next() }
        }

        assertTrue(exists, "flyway_schema_history 테이블이 없습니다")
    }

    @Test
    fun `core domain의 Entity와 Repository 등록 설정을 가져온다`() {
        assertTrue(context.getBeanNamesForType(JpaConfig::class.java).isNotEmpty())
    }

    @Test
    fun `core domain의 Clock과 BusinessDay를 주입받는다`() {
        assertEquals(1, context.getBeanNamesForType(Clock::class.java).size)
        assertTrue(context.getBeanNamesForType(BusinessDay::class.java).isNotEmpty())
    }

    @Test
    fun `API 키가 없어도 뜨고 LlmClient를 주입받는다`() {
        assertTrue(context.getBeanNamesForType(LlmClient::class.java).isNotEmpty())
    }

    @Test
    fun `사주 계산은 기둥을 코드로, 흐름 점수를 LLM으로 구한다`() {
        assertEquals("rule:v1", context.getBean(PillarCalculator::class.java).engineId)
        assertEquals("llm:v1", context.getBean(FlowScoreCalculator::class.java).engineId)
        assertEquals("llm:v1", context.getBean(DailyFlowCalculator::class.java).engineId)
        assertTrue(context.getBeanNamesForType(SajuCalculation::class.java).isNotEmpty())
    }
}
