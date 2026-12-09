package com.moun.app.support.testsupport.db

import com.mysql.cj.jdbc.MysqlDataSource
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.sql.Connection
import kotlin.test.assertEquals

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DatabaseCleanerTest {
    private val mysql = MySqlTestContainer.mysql
    private lateinit var dataSource: MysqlDataSource

    @BeforeAll
    fun setUp() {
        mysql.start()
        dataSource = MysqlDataSource().apply {
            setURL(mysql.jdbcUrl)
            user = mysql.username
            setPassword(mysql.password)
        }
    }

    @Test
    fun `외래 키가 있어도 모든 테이블을 비우고, Flyway 이력 테이블은 남긴다`() {
        dataSource.connection.use { connection ->
            connection.execute("CREATE TABLE parent (id BIGINT PRIMARY KEY)")
            connection.execute(
                "CREATE TABLE child (id BIGINT PRIMARY KEY, parent_id BIGINT, " +
                    "FOREIGN KEY (parent_id) REFERENCES parent (id))",
            )
            connection.execute("CREATE TABLE flyway_schema_history (installed_rank INT PRIMARY KEY)")
            connection.execute("INSERT INTO parent VALUES (1)")
            connection.execute("INSERT INTO child VALUES (1, 1)")
            connection.execute("INSERT INTO flyway_schema_history VALUES (1)")
        }

        DatabaseCleaner(dataSource).clean()

        dataSource.connection.use { connection ->
            assertEquals(0, connection.count("parent"))
            assertEquals(0, connection.count("child"))
            assertEquals(1, connection.count("flyway_schema_history"))
            connection.execute("DROP TABLE child, parent, flyway_schema_history")
        }
    }

    @Test
    fun `남길 테이블을 넘겨도 Flyway 이력 테이블은 남긴다`() {
        dataSource.connection.use { connection ->
            connection.execute("CREATE TABLE lookup (id BIGINT PRIMARY KEY)")
            connection.execute("CREATE TABLE flyway_schema_history (installed_rank INT PRIMARY KEY)")
            connection.execute("INSERT INTO lookup VALUES (1)")
            connection.execute("INSERT INTO flyway_schema_history VALUES (1)")
        }

        DatabaseCleaner(dataSource, excludedTables = setOf("lookup")).clean()

        dataSource.connection.use { connection ->
            assertEquals(1, connection.count("lookup"))
            assertEquals(1, connection.count("flyway_schema_history"))
            connection.execute("DROP TABLE lookup, flyway_schema_history")
        }
    }

    private fun Connection.execute(sql: String) {
        createStatement().use { it.execute(sql) }
    }

    private fun Connection.count(table: String): Int =
        createStatement().use { statement ->
            statement.executeQuery("SELECT COUNT(*) FROM `$table`").use { rs ->
                rs.next()
                rs.getInt(1)
            }
        }
}
