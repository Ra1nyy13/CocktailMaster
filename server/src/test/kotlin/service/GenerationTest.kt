package service

import application.ApiException
import database.repository.ExposedGenerationQuotaRepository
import integration.gemini.GeminiClient
import support.recipeDraft
import com.sun.net.httpserver.HttpServer
import database.DatabaseMigrator
import database.repository.ExposedIngredientRepository
import com.zaxxer.hikari.HikariDataSource
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.jetbrains.exposed.v1.jdbc.Database
import java.net.InetSocketAddress
import java.net.URI
import java.time.Duration
import support.TestDatabaseConfig
import kotlin.test.*
import kotlin.uuid.Uuid

/** Проверяет адаптер Gemini и атомарность квот на реальной базе с изолированной схемой. */
class GenerationTest {
    /** Создаёт уникальную схему и удаляет только данные этого запуска. */
    private fun isolatedDb(test: (Database) -> Unit) {
        val config = TestDatabaseConfig.fromEnvironment()
        config.isolatedSchema { schema ->
            HikariDataSource(config.poolConfig(schema)).use { pool ->
                DatabaseMigrator().migrate(pool)
                test(Database.connect(pool))
            }
        }
    }

    /** Две установки конкурируют за общий бюджет, отказ установки не расходует глобальную попытку. */
    @Test
    fun atomicQuota() = isolatedDb { db ->
        runBlocking {
            val repository = ExposedIngredientRepository(db)
            val provider = RecipeProvider { recipeDraft(it) }
            val ids = repository.getPage(2, 0).items.map { it.id }
            val installation = Uuid.random()
            val service = GenerationService(repository, ExposedGenerationQuotaRepository(db), provider, serverLimit = 2, installationLimit = 1)
            service.generate("first", installation, ids)
            val restarted = GenerationService(repository, ExposedGenerationQuotaRepository(db), provider, serverLimit = 2, installationLimit = 1)
            val personal = assertFailsWith<ApiException> { restarted.generate("second", installation, ids) }
            assertEquals(HttpStatusCode.TooManyRequests, personal.status)
            assertTrue(personal.retry!! > 0)
            val attempts = (1..2).map { async {
                try {
                    restarted.generate(it.toString(), Uuid.random(), ids)
                    200
                } catch (failure: ApiException) { failure.status.value }
            } }.awaitAll()
            assertEquals(listOf(200, 429), attempts.sorted())
        }
    }

    /** Подменяет внешний HTTP-сервис и проверяет успех, повреждённый ответ, отказ и тайм-аут. */
    @Test
    fun geminiTransport() = isolatedDb { db ->
        runBlocking {
            val items = ExposedIngredientRepository(db).getPage(2,0).items
            val portions = items.joinToString(",") { """{"catalogId":"${it.id}","amount":2,"unit":"G"}""" }
            val steps = items.joinToString(",") { """{"type":"INGREDIENT","catalogId":"${it.id}","action":"ADD"}""" }
            val recipe = """{"name":"Тест","instructions":"Смешайте","method":"BUILD","ingredients":[$portions],"steps":[$steps]}"""
            val response = buildJsonObject {
                putJsonArray("candidates") { addJsonObject {
                    put("finishReason","STOP")
                    putJsonObject("content") { putJsonArray("parts") { addJsonObject { put("text",recipe) } } }
                } }
            }.toString()
            val stub = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            stub.createContext("/") { exchange ->
                exchange.use {
                    val path = it.requestURI.path
                    if (path == "/slow") Thread.sleep(300)
                    val bytes = (if (path == "/bad") "{}" else response).toByteArray()
                    it.sendResponseHeaders(if (path == "/down") 503 else 200, bytes.size.toLong())
                    it.responseBody.write(bytes)
                }
            }
            stub.start()
            try {
                /** Создаёт клиент с тестовым адресом и управляемым тайм-аутом. */
                fun client(path: String, ms: Long = 5000) = GeminiClient("test","test",
                    URI.create("http://127.0.0.1:${stub.address.port}/$path"), Duration.ofMillis(ms))
                val result = client("ok").generate(items)
                assertEquals(2, result.ingredients.size)
                assertEquals(502, assertFailsWith<ApiException> { client("bad").generate(items) }.status.value)
                assertEquals(503, assertFailsWith<ApiException> { client("down").generate(items) }.status.value)
                assertEquals(504, assertFailsWith<ApiException> { client("slow",50).generate(items) }.status.value)
            } finally { stub.stop(0) }
        }
    }
}
