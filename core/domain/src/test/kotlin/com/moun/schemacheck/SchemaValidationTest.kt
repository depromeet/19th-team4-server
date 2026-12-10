package com.moun.schemacheck

import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.persistence.autoconfigure.EntityScan
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * 스크립트로 만든 테이블과 Entity가 다르면 앱이 뜨지 않는다(`ddl-auto: validate`).
 *
 * 다른 테스트가 이 Entity를 찾지 않도록 `com.moun.app.domain` 밖에 둔다.
 */
class SchemaValidationTest {

    @Test
    fun `테이블이 없는 Entity가 있으면 앱이 뜨지 않는다`() {
        val error = assertFailsWith<Exception> {
            SpringApplicationBuilder(MismatchApp::class.java)
                .properties("spring.config.import=classpath:domain.yml")
                .run()
                .close()
        }

        val messages = generateSequence<Throwable>(error) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
        assertTrue("no_such_table" in messages, messages)
    }
}

@Entity
@Table(name = "no_such_table")
class NoTableEntity(
    @Id
    val id: Long = 0,
)

@Configuration(proxyBeanMethods = false)
@EnableAutoConfiguration
@EntityScan(basePackageClasses = [NoTableEntity::class])
@ImportTestcontainers(MySqlTestContainer::class)
class MismatchApp
