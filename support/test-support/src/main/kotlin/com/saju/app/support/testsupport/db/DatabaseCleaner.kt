package com.saju.app.support.testsupport.db

import javax.sql.DataSource

/**
 * 현재 스키마의 모든 테이블을 비운다. Flyway 이력 테이블은 비우지 않는다.
 *
 * `@Transactional`을 붙이지 않는 `@SpringBootTest`에서 테스트가 끝날 때 호출한다.
 *
 * ```
 * @AfterEach
 * fun tearDown() = DatabaseCleaner(dataSource).clean()
 * ```
 *
 * 테이블 목록은 `information_schema`에서 읽으므로 테이블 이름을 몰라도 된다.
 *
 * @param excludedTables Flyway 이력 테이블 말고 더 남길 테이블. Flyway 이력 테이블은 항상 남긴다.
 */
class DatabaseCleaner(
    private val dataSource: DataSource,
    excludedTables: Set<String> = emptySet(),
) {
    private val excludedTables: Set<String> = excludedTables + FLYWAY_HISTORY_TABLE

    fun clean() {
        dataSource.connection.use { connection ->
            val tables = connection.prepareStatement(TABLES_QUERY).use { statement ->
                statement.executeQuery().use { rs ->
                    buildList { while (rs.next()) add(rs.getString(1)) }
                }
            }.filterNot { it in excludedTables }

            if (tables.isEmpty()) return

            connection.createStatement().use { statement ->
                statement.execute("SET FOREIGN_KEY_CHECKS = 0")
                try {
                    tables.forEach { statement.execute("TRUNCATE TABLE `$it`") }
                } finally {
                    statement.execute("SET FOREIGN_KEY_CHECKS = 1")
                }
            }
        }
    }

    companion object {
        const val FLYWAY_HISTORY_TABLE = "flyway_schema_history"

        private const val TABLES_QUERY =
            "SELECT table_name FROM information_schema.tables " +
                "WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'"
    }
}
