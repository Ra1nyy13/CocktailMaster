package config

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Проверяет чтение и валидацию переменных окружения. */
class ServerConfigTest {

    /** Проверяет успешное чтение обязательных настроек. */
    @Test
    fun `valid environment creates server config`() {
        // Arrange
        val environment = mapOf(
            "DB_URL" to "jdbc:postgresql://127.0.0.1:5432/cocktailmaster",
            "DB_USER" to "cocktailmaster_app",
            "DB_PASSWORD" to "1234",
            "ADMIN_TOKEN" to "token1234"
        )

        // Act
        val serverConfig = ServerConfig.fromEnvironment(environment)

        // Assert
        assertEquals(
            "jdbc:postgresql://127.0.0.1:5432/cocktailmaster",
            serverConfig.dbUrl
        )
        assertEquals("cocktailmaster_app", serverConfig.dbUser)
        assertFalse(serverConfig.generationEnabled)
    }

    /** Проверяет диагностику отсутствующего пароля. */
    @Test
    fun `missing DB_PASSWORD throws exception`() {
        // Arrange
        val environment = mapOf(
            "DB_URL" to "jdbc:postgresql://127.0.0.1:5432/cocktailmaster",
            "DB_USER" to "cocktailmaster_app",
            "ADMIN_TOKEN" to "token1234"
        )

        // Act + Assert
        val exception = assertFailsWith<IllegalArgumentException> {
            ServerConfig.fromEnvironment(environment)
        }

        // Assert
        assertEquals("DB_PASSWORD is missing", exception.message)
    }

    /** Проверяет отказ при некорректном логическом значении. */
    @Test
    fun `invalid GENERATION_ENABLED throws exception`() {
        // Arrange
        val environment = mapOf(
            "DB_URL" to "jdbc:postgresql://127.0.0.1:5432/cocktailmaster",
            "DB_USER" to "cocktailmaster_app",
            "DB_PASSWORD" to "1234",
            "ADMIN_TOKEN" to "token1234",
            "GENERATION_ENABLED" to "invalid"
        )

        // Act + Assert
        val exception = assertFailsWith<IllegalArgumentException> {
            ServerConfig.fromEnvironment(environment)
        }

        // Assert
        assertEquals("GENERATION_ENABLED must be true or false", exception.message)
    }

    /** Проверяет отказ при пустом обязательном значении. */
    @Test
    fun `blank required parameters throw exception`() {
        // Arrange
        val environment = mapOf(
            "DB_URL" to "jdbc:postgresql://127.0.0.1:5432/cocktailmaster",
            "DB_USER" to "",
            "DB_PASSWORD" to "1234",
            "ADMIN_TOKEN" to "token1234"
        )


        // Act + Assert
        val exception = assertFailsWith<IllegalArgumentException> {
            ServerConfig.fromEnvironment(environment)
        }

        // Assert
        assertEquals("DB_USER must not be blank", exception.message)

    }

    /** Проверяет включение провайдера с заданными параметрами. */
    @Test
    fun `generation is enabled when configured true`() {
        // Arrange
        val environment = mapOf(
            "DB_URL" to "jdbc:postgresql://127.0.0.1:5432/cocktailmaster",
            "DB_USER" to "cocktailmaster_app",
            "DB_PASSWORD" to "1234",
            "ADMIN_TOKEN" to "token1234",
            "GEMINI_API_KEY" to "test",
            "GEMINI_MODEL" to "test",
            "GENERATION_ENABLED" to "true"
        )

        // Act
        val config = ServerConfig.fromEnvironment(environment)

        // Assert
        assertTrue(config.generationEnabled)
    }

    /** При включении генерации требует оба параметра провайдера. */
    @Test
    fun requiresGeminiSettingsWhenEnabled() {
        val settings = mapOf(
            "DB_URL" to "jdbc:postgresql://localhost/cocktailmaster",
            "DB_USER" to "example", "DB_PASSWORD" to "example", "ADMIN_TOKEN" to "example",
            "GENERATION_ENABLED" to "true", "GEMINI_API_KEY" to "test", "GEMINI_MODEL" to "test"
        )
        for (missing in listOf("GEMINI_API_KEY", "GEMINI_MODEL")) {
            assertEquals("$missing is missing", assertFailsWith<IllegalArgumentException> {
                ServerConfig.fromEnvironment(settings - missing)
            }.message)
        }
    }

    /** Проверяет приоритет явного DB_URL перед составным адресом Render. */
    @Test
    fun explicitDatabaseUrlTakesPrecedence() {
        val url = "jdbc:postgresql://localhost/cocktailmaster"
        val config = ServerConfig.fromEnvironment(mapOf(
            "DB_URL" to url, "DB_HOST" to "another-host", "DB_PORT" to "5433", "DB_NAME" to "another-db",
            "DB_USER" to "example", "DB_PASSWORD" to "example", "ADMIN_TOKEN" to "example"
        ))
        assertEquals(url, config.dbUrl)
    }
}
