package support

import kotlin.test.*

/** Проверяет защиту от запуска тестов на рабочей БД. */
class TestDatabaseConfigTest {
    private val env = mapOf(
        "TEST_DB_URL" to "jdbc:postgresql://127.0.0.1:5432/cocktailmaster_test",
        "TEST_DB_USER" to "test",
        "TEST_DB_PASSWORD" to "example"
    )

    /** Принимает адрес локальной тестовой БД. */
    @Test
    fun acceptsLocalTestDatabase() {
        assertEquals(env["TEST_DB_URL"], TestDatabaseConfig.fromEnvironment(env).url)
    }

    /** Отклоняет рабочую БД, удалённый хост и смену схемы в пользовательском URL. */
    @Test
    fun rejectsUnsafeUrls() {
        for (url in listOf(
            "jdbc:postgresql://localhost:5432/cocktailmaster",
            "jdbc:postgresql://db.example.org/cocktailmaster_test",
            "jdbc:postgresql://localhost/cocktailmaster_test?currentSchema=public"
        )) assertFailsWith<IllegalArgumentException> { TestDatabaseConfig.fromEnvironment(env + ("TEST_DB_URL" to url)) }
    }

    /** Каждая тестовая переменная обязательна. */
    @Test
    fun requiresAllVariables() {
        for (key in env.keys) {
            assertContains(assertFailsWith<IllegalArgumentException> {
                TestDatabaseConfig.fromEnvironment(env - key)
            }.message.orEmpty(), key)
        }
    }
}
