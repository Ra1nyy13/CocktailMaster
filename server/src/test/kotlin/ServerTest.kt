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
    fun disabledGeneration() = withCatalog {
        client.post("/api/v1/generate").checkError(HttpStatusCode.ServiceUnavailable, "GENERATION_UNAVAILABLE")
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

    private fun HttpRequestBuilder.payload(json: String, token: String?) {
        contentType(ContentType.Application.Json)
        if (token != null) bearerAuth(token)
        setBody(json)
    }

    private fun createBody(id: Uuid) =
        """{"id":"$id","name":"Тест","categoryCode":"FRUIT","allowedActions":["ADD","SLICE"],"assetKey":"lime"}"""

    @Test
    fun protectedCreate() = withCatalog {
        val id = Uuid.random()
        val body = createBody(id)
        for (token in listOf(null, "wrong")) {
            val response = client.post(path) { payload(body, token) }
            response.checkError(HttpStatusCode.Unauthorized, "UNAUTHORIZED")
            assertEquals("Bearer realm=\"admin\"", response.headers[HttpHeaders.WWWAuthenticate])
        }
        for (bad in listOf(body.replace("Тест", " "), body.replace("FRUIT", "???"),
            body.replace("SLICE", "UNKNOWN"), body.replace("ADD", "SQUEEZE"))) {
            client.post(path) { payload(bad, "test-token") }
                .checkError(HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_DATA")
        }
        try {
            val result = client.post(path) { payload(body, "test-token") }
            assertEquals(HttpStatusCode.Created, result.status)
            assertEquals("$path/$id", result.headers[HttpHeaders.Location])
            client.post(path) { payload(body, "test-token") }.checkError(HttpStatusCode.Conflict, "INGREDIENT_ID_CONFLICT")
        } finally {
            client.delete("$path/$id") { bearerAuth("test-token") }
        }
    }

    @Test
    fun updateAndDelete() = withCatalog {
        val id = Uuid.random()
        val url = "$path/$id"
        val update = """{"name":"Изменён","categoryCode":"HERB","allowedActions":["ADD"],"assetKey":null}"""
        suspend fun replace(body: String) = client.put(url) { payload(body, "test-token") }
        client.put(url) { payload(update, null) }.checkError(HttpStatusCode.Unauthorized, "UNAUTHORIZED")
        client.delete(url).checkError(HttpStatusCode.Unauthorized, "UNAUTHORIZED")
        replace(update).checkError(HttpStatusCode.NotFound, "INGREDIENT_NOT_FOUND")
        assertEquals(HttpStatusCode.Created, client.post(path) { payload(createBody(id), "test-token") }.status)
        try {
            val original = client.get(url).bodyAsText()
            replace(update.replace(",\"assetKey\":null", "")).checkError(HttpStatusCode.BadRequest, "INVALID_REQUEST")
            replace(update.replace("ADD", "MUDDLE")).checkError(HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_DATA")
            replace(update.replace("HERB", "UNKNOWN")).checkError(HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_DATA")
            assertEquals(original, client.get(url).bodyAsText())
            val result = replace(update)
            assertEquals(HttpStatusCode.OK, result.status)
            val ingredient = Json.parseToJsonElement(result.bodyAsText()).jsonObject
            assertEquals(JsonNull, ingredient.getValue("assetKey"))
            assertEquals(JsonArray(listOf(JsonPrimitive("ADD"))), ingredient.getValue("allowedActions").jsonArray)
        } finally {
            val result = client.delete(url) { bearerAuth("test-token") }
            assertEquals(HttpStatusCode.NoContent, result.status)
            assertTrue(result.bodyAsText().isEmpty())
            assertNotNull(Uuid.parseOrNull(result.headers["X-Request-ID"].orEmpty()))
        }
        client.delete(url) { bearerAuth("test-token") }.checkError(HttpStatusCode.NotFound, "INGREDIENT_NOT_FOUND")
    }
}
