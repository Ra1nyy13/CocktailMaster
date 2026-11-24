package com.cocktailmaster

import com.cocktailmaster.config.ServerConfig
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.*
import kotlinx.serialization.json.*
import kotlin.test.*
import kotlin.uuid.Uuid

class ServerTest {
    private fun withCatalog(test: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        environment { config = MapApplicationConfig() }
        val config = ServerConfig.fromEnvironment(mapOf(
            "DB_URL" to System.getenv("TEST_DB_URL"),
            "DB_USER" to System.getenv("TEST_DB_USER"),
            "DB_PASSWORD" to System.getenv("TEST_DB_PASSWORD"),
            "ADMIN_TOKEN" to "test-token"
        ))
        application { configureServer(config) }
        test()
    }

    private val path = "/api/v1/ingredients"

    private suspend fun HttpResponse.checkError(statusCode: HttpStatusCode, code: String) {
        assertEquals(statusCode, status)
        assertNotNull(Uuid.parseOrNull(headers["X-Request-ID"].orEmpty()))
        val error = Json.parseToJsonElement(bodyAsText()).jsonObject.getValue("error").jsonObject
        assertEquals(code, error.getValue("code").jsonPrimitive.content)
        assertNotNull(error.getValue("details").jsonArray)
    }

    @Test
    fun publicReads() = withCatalog {
        val result = client.get(path) { header("X-Request-ID", "client-value") }
        assertEquals(HttpStatusCode.OK, result.status)
        assertNotNull(Uuid.parseOrNull(result.headers["X-Request-ID"].orEmpty()))
        val page = Json.parseToJsonElement(result.bodyAsText()).jsonObject
        assertEquals(50, page.getValue("limit").jsonPrimitive.int)
        val id = page.getValue("items").jsonArray.first().jsonObject.getValue("id").jsonPrimitive.content
        assertEquals(HttpStatusCode.OK, client.get("$path/$id").status)
        for (suffix in listOf("/invalid", "?limit=0", "?limit=101", "?offset=-1", "?offset=x")) {
            client.get(path + suffix).checkError(HttpStatusCode.BadRequest, "INVALID_REQUEST")
        }
        client.get("$path/${Uuid.random()}").checkError(HttpStatusCode.NotFound, "INGREDIENT_NOT_FOUND")
    }
}
