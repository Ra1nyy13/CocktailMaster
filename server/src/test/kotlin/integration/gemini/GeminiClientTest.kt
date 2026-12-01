package integration.gemini

import com.sun.net.httpserver.HttpServer
import domain.error.GenerationUnavailable
import domain.error.GenerationTimeout
import domain.error.InvalidGenerationResult
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import support.catalog
import java.net.InetSocketAddress
import java.net.URI
import java.time.Duration
import kotlin.test.*

/** Проверяет адаптер через HTTP-заглушку без PostgreSQL. */
class GeminiClientTest {
    /** Подменяет внешний HTTP-сервис и проверяет успех, повреждённый ответ, отказ и тайм-аут. */
    @Test
    fun geminiTransport() = runBlocking {
        val items = catalog(2)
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
            assertFailsWith<InvalidGenerationResult> { client("bad").generate(items) }
            assertFailsWith<GenerationUnavailable> { client("down").generate(items) }
            assertFailsWith<GenerationTimeout> { client("slow",50).generate(items) }
            Unit
        } finally { stub.stop(0) }
    }
}
