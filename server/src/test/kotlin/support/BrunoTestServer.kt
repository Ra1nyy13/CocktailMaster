package support

import application.configureServer
import config.ServerConfig
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.uuid.Uuid

/** Прогоняет коллекцию против Ktor и изолированной PostgreSQL с подставным провайдером. */
fun main(args: Array<String>) {
    val collection = File(args[0]).absoluteFile
    val report = File(args[1]).absoluteFile
    report.parentFile.mkdirs()

    val database = TestDatabaseConfig.fromEnvironment()
    val token = Uuid.random().toString()
    database.isolatedSchema { schema ->
        val config = ServerConfig.fromEnvironment(mapOf(
            "DB_URL" to "${database.url}?currentSchema=$schema",
            "DB_USER" to database.user,
            "DB_PASSWORD" to database.password,
            "ADMIN_TOKEN" to token,
            "GENERATION_ENABLED" to "true",
            "GEMINI_MODEL" to "test",
            "GEMINI_API_KEY" to "unused"
        ))
        val server = embeddedServer(Netty, host = "127.0.0.1", port = 0) {
            configureServer(config, FakeRecipeProvider())
        }.start()
        try {
            val port = runBlocking { server.engine.resolvedConnectors().single().port }
            val process = ProcessBuilder(
                System.getenv("BRUNO_EXECUTABLE") ?: "bru", "run", "--env", "test",
                "--env-var", "baseUrl=http://127.0.0.1:$port",
                "--env-var", "testIngredientId=${Uuid.random()}",
                "--reporter-junit", report.path, "--reporter-skip-all-headers", "--noproxy"
            ).directory(collection).inheritIO().apply {
                environment()["ADMIN_TOKEN"] = token
            }.start()
            try {
                check(process.waitFor(90, TimeUnit.SECONDS)) { "Bruno не завершил проверку за 90 секунд" }
                check(process.exitValue() == 0) { "Bruno завершил проверку с кодом ${process.exitValue()}" }
            } finally {
                if (process.isAlive) process.destroyForcibly()
            }
        } finally {
            server.stop(0, 5_000)
        }
    }
}
