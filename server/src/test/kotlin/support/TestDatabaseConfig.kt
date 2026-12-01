package support

import com.zaxxer.hikari.HikariConfig
import java.sql.DriverManager
import kotlin.uuid.Uuid

/** Настройки тестовой БД и жизненный цикл временной схемы. */
class TestDatabaseConfig private constructor(
    val url: String,
    val user: String,
    val password: String
) {
    /** Готовит пул для указанной схемы. */
    fun poolConfig(schema: String) = HikariConfig().apply {
        jdbcUrl = url
        username = user
        password = this@TestDatabaseConfig.password
        this.schema = schema
        maximumPoolSize = 2
    }

    /** Создаёт уникальную схему и удаляет её после закрытия тестового приложения или пула. */
    fun <T> isolatedSchema(test: (String) -> T): T {
        val schema = "test_" + Uuid.random().toString().replace("-", "")
        DriverManager.getConnection(url, user, password).use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("CREATE SCHEMA $schema")
                try {
                    return test(schema)
                } finally {
                    statement.execute("DROP SCHEMA $schema CASCADE")
                }
            }
        }
    }

    companion object {
        private val localTestUrl = Regex("""jdbc:postgresql://(?:localhost|127\.0\.0\.1|\[::1\])(?::[0-9]+)?/cocktailmaster_test""")

        /** Проверяет обязательные значения и допускает только отдельную локальную тестовую БД. */
        fun fromEnvironment(environment: Map<String, String> = System.getenv()): TestDatabaseConfig {
            val url = environment.required("TEST_DB_URL")
            require(localTestUrl.matches(url)) { "TEST_DB_URL должен указывать на локальную cocktailmaster_test" }
            return TestDatabaseConfig(url, environment.required("TEST_DB_USER"), environment.required("TEST_DB_PASSWORD"))
        }

        /** Читает обязательную непустую переменную без подстановки рабочих настроек. */
        private fun Map<String, String>.required(key: String) =
            requireNotNull(get(key)?.takeIf(String::isNotBlank)) { "$key не задана" }
    }
}
