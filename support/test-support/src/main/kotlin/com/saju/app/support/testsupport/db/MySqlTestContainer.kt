package com.saju.app.support.testsupport.db

import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.testcontainers.mysql.MySQLContainer
import org.testcontainers.utility.DockerImageName

/**
 * 테스트 JVM에 하나만 띄우는 MySQL 컨테이너.
 *
 * ```
 * @DataJpaTest
 * @AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
 * @ImportTestcontainers(MySqlTestContainer::class)
 * class WishRepositoryTest { ... }
 * ```
 *
 * 연결 정보는 `@ServiceConnection`으로 넘긴다. `@DataJpaTest`와 `@SpringBootTest`처럼
 * Spring 컨텍스트가 달라도 같은 컨테이너를 쓴다.
 */
interface MySqlTestContainer {
    companion object {
        @JvmField
        @field:ServiceConnection
        val mysql: MySQLContainer = SharedMySqlContainer(DockerImageName.parse(MYSQL_IMAGE))
    }
}

/** 운영 MySQL 버전이 정해지면 같은 버전으로 맞춘다. */
private const val MYSQL_IMAGE = "mysql:8.4"

/**
 * Spring 컨텍스트가 닫혀도 멈추지 않는 컨테이너.
 *
 * Spring Boot는 `@ImportTestcontainers`로 가져온 컨테이너도 Spring 컨텍스트가 닫힐 때 멈춘다.
 * 컨테이너를 JVM에서 공유하므로, `@DirtiesContext`나 컨텍스트 캐시 제거로 컨텍스트 하나가 닫히면
 * 아직 살아 있는 다른 컨텍스트들이 DB를 잃는다. 그래서 멈추지 않게 하고,
 * JVM이 끝날 때 Testcontainers(Ryuk)가 컨테이너를 정리하게 한다.
 */
private class SharedMySqlContainer(image: DockerImageName) : MySQLContainer(image) {
    override fun stop() {
        // 의도적으로 비워 둔다. 위 설명 참고.
    }
}
