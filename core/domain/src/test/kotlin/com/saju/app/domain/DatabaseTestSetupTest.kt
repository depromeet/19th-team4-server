package com.saju.app.domain

import com.saju.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.jdbc.core.JdbcTemplate
import kotlin.test.assertTrue

/**
 * Repository 테스트가 쓰는 설정이 동작하는지 확인한다.
 * Repository 테스트도 이 클래스와 같은 어노테이션 세 개를 붙인다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportTestcontainers(MySqlTestContainer::class)
class DatabaseTestSetupTest {
    @Autowired
    lateinit var jdbcTemplate: JdbcTemplate

    @Test
    fun `운영과 같은 MySQL 컨테이너에 연결된다`() {
        val version = jdbcTemplate.queryForObject("SELECT VERSION()", String::class.java)

        assertTrue(version.orEmpty().startsWith("8.4"), "MySQL 버전: $version")
    }
}
