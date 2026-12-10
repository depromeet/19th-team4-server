package com.moun.app.domain

import com.moun.app.domain.migrationprobe.MigrationProbe
import com.moun.app.domain.migrationprobe.MigrationProbeRepository
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.jdbc.core.JdbcTemplate
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 스키마를 만드는 과정이 운영과 같은지 확인한다.
 * Flyway가 db/migration 스크립트를 실행하고, Hibernate가 `ddl-auto: validate`로 검사한 뒤, Repository가 등록된다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportTestcontainers(MySqlTestContainer::class)
class MigrationSetupTest {
    @Autowired
    lateinit var jdbcTemplate: JdbcTemplate

    @Autowired
    lateinit var repository: MigrationProbeRepository

    @Test
    fun `Flyway가 스크립트를 실행하고 기록한다`() {
        val applied = jdbcTemplate.queryForList(
            "SELECT version FROM flyway_schema_history WHERE success = 1",
            String::class.java,
        )

        assertTrue("0.1" in applied, "실행한 버전: $applied")
    }

    @Test
    fun `스크립트로 만든 테이블에 Entity를 저장하고 읽는다`() {
        val saved = repository.saveAndFlush(MigrationProbe("probe"))

        assertEquals("probe", repository.findById(saved.id).orElseThrow().name)
    }
}
