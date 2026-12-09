package com.moun.app.api

import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.context.ImportTestcontainers

@SpringBootTest
@ImportTestcontainers(MySqlTestContainer::class)
class PublicApiApplicationTest {

    @Test
    fun `애플리케이션 컨텍스트가 뜬다`() {
    }
}
