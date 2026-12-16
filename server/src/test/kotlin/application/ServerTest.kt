package application

import config.ServerConfig
import support.TestDatabaseConfig
import support.recipeDraft
import service.RecipeProvider
import domain.error.GenerationTimeout
import domain.error.GenerationUnavailable
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.*
import kotlinx.serialization.json.*
import kotlin.test.*
import kotlin.uuid.Uuid

/** Проверяет HTTP-контракт на отдельной PostgreSQL. */
class ServerTest {
    /** Запускает тестовое приложение с миграциями и тестовым административным токеном. */
    private fun withCatalog(
        enabled: Boolean = false,
        provider: RecipeProvider = RecipeProvider { error("Запрос должен быть отклонён до генерации") },
        test: suspend ApplicationTestBuilder.() -> Unit
    ) {
        val database = TestDatabaseConfig.fromEnvironment()
        database.isolatedSchema { schema ->
            testApplication {
                environment { config = MapApplicationConfig() }
                val config = ServerConfig.fromEnvironment(mapOf(
                    "DB_URL" to "${database.url}?currentSchema=$schema",
                    "DB_USER" to database.user,
                    "DB_PASSWORD" to database.password,
                    "ADMIN_TOKEN" to "test-token",
                    "GENERATION_ENABLED" to enabled.toString(),
                    "GEMINI_MODEL" to "local-test",
                    "GEMINI_API_KEY" to "unused"
                ))
                application { configureServer(config, provider) }
                test()
            }
        }
    }

    private val path = "/api/v1/ingredients"

    /** Сверяет статус, код, подробности ошибки и идентификатор запроса. */
    private suspend fun HttpResponse.checkError(statusCode: HttpStatusCode, code: String, reason: String? = null) {
        assertEquals(statusCode, status)
        assertNotNull(Uuid.parseOrNull(headers["X-Request-ID"].orEmpty()))
        val error = Json.parseToJsonElement(bodyAsText()).jsonObject.getValue("error").jsonObject
        assertEquals(code, error.getValue("code").jsonPrimitive.content)
        val details = error.getValue("details").jsonArray
        assertTrue(error.getValue("message").jsonPrimitive.content.isNotBlank())
        reason?.let { assertEquals(it, details.single().jsonObject.getValue("reason").jsonPrimitive.content) }
        if (code in setOf("INVALID_INGREDIENT_DATA", "INVALID_INGREDIENT_SELECTION")) {
            assertTrue(details.single().jsonObject.getValue("reason").jsonPrimitive.content.isNotBlank())
            assertTrue(details.single().jsonObject.getValue("message").jsonPrimitive.content.isNotBlank())
        }
    }

    /** Проверяет корневой health-маршрут и отсутствие примеров из шаблона Ktor. */
    @Test
    fun health() = withCatalog {
        val health = client.get("/health")
        assertEquals(HttpStatusCode.OK, health.status)
        assertEquals(JsonPrimitive("ok"), Json.parseToJsonElement(health.bodyAsText()).jsonObject["status"])
        assertNotNull(Uuid.parseOrNull(health.headers["X-Request-ID"].orEmpty()))
        assertEquals(HttpStatusCode.MethodNotAllowed, client.post("/health").status)
        for (path in listOf("/", "/json/kotlinx-serialization")) assertEquals(HttpStatusCode.NotFound, client.get(path).status)
    }

    /** Проверяет отказ до чтения тела при выключенной генерации. */
    @Test
    fun disabledGeneration() = withCatalog {
        client.post("/api/v1/generate").checkError(HttpStatusCode.ServiceUnavailable, "GENERATION_UNAVAILABLE")
    }

    /** Проверяет входной контроль и ограничение частоты до обращения к провайдеру. */
    @Test
    fun generationErrors() = withCatalog(enabled = true) {
        val url = "/api/v1/generate"
        val id = Uuid.random().toString()
        client.post(url).checkError(HttpStatusCode.BadRequest, "INVALID_REQUEST")
        repeat(2) {
            client.post(url) {
                header("X-Installation-ID", id)
                payload("""{"ingredientIds":[]}""", null)
            }.checkError(HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_SELECTION")
        }
        val blocked = client.post(url)
        blocked.checkError(HttpStatusCode.TooManyRequests, "GENERATION_RATE_LIMITED")
        assertTrue(blocked.headers["Retry-After"]!!.toInt() in 1..60)
    }

    /** Проверяет публичную пагинацию и ответы при ошибочных параметрах. */
    @Test
    fun publicReads() = withCatalog {
        val result = client.get(path) { header("X-Request-ID", "client-value") }
        assertEquals(HttpStatusCode.OK, result.status)
        assertNotNull(Uuid.parseOrNull(result.headers["X-Request-ID"].orEmpty()))
        val page = Json.parseToJsonElement(result.bodyAsText()).jsonObject
        assertEquals(50, page.getValue("limit").jsonPrimitive.int)
        val id = page.getValue("items").jsonArray.first().jsonObject.getValue("id").jsonPrimitive.content
        assertEquals(HttpStatusCode.OK, client.get("$path/$id").status)
        val selected = client.get("$path/$id")
        val item = Json.parseToJsonElement(selected.bodyAsText()).jsonObject
        assertEquals(id, item.getValue("id").jsonPrimitive.content)
        assertTrue(item.getValue("name").jsonPrimitive.content.isNotBlank())
        assertContains(item.getValue("allowedActions").jsonArray, JsonPrimitive("ADD"))
        assertEquals(setOf("code", "displayName"), item.getValue("category").jsonObject.keys)
        for ((limit, offset, expectedSize) in listOf(Triple(1, 0, 1), Triple(100, 3, 6), Triple(100, 9, 0))) {
            val resultPage = Json.parseToJsonElement(client.get("$path?limit=$limit&offset=$offset").bodyAsText()).jsonObject
            assertEquals(limit, resultPage.getValue("limit").jsonPrimitive.int)
            assertEquals(offset, resultPage.getValue("offset").jsonPrimitive.int)
            assertEquals(9, resultPage.getValue("total").jsonPrimitive.int)
            assertEquals(expectedSize, resultPage.getValue("items").jsonArray.size)
        }
        for (suffix in listOf("/invalid", "?limit=0", "?limit=101", "?offset=-1", "?offset=x")) {
            client.get(path + suffix).checkError(HttpStatusCode.BadRequest, "INVALID_REQUEST")
        }
        client.get("$path/${Uuid.random()}").checkError(HttpStatusCode.NotFound, "INGREDIENT_NOT_FOUND")
    }

    /** Добавляет JSON и при необходимости Bearer-токен. */
    private fun HttpRequestBuilder.payload(json: String, token: String?) {
        contentType(ContentType.Application.Json)
        if (token != null) bearerAuth(token)
        setBody(json)
    }

    /** Возвращает корректное тело создания с указанным UUID. */
    private fun createBody(id: Uuid) =
        """{"id":"$id","name":"Тест","categoryCode":"FRUIT","allowedActions":["ADD","SLICE"],"assetKey":"lime"}"""

    /** Проверяет авторизацию, валидацию, создание и конфликт UUID. */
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
        for (invalid in listOf("{", body.replace(id.toString(), "bad-uuid"))) {
            client.post(path) { payload(invalid, "test-token") }.checkError(HttpStatusCode.BadRequest, "INVALID_REQUEST")
        }
        client.post(path) { payload(body.replace("SLICE", "ADD"), "test-token") }
            .checkError(HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_DATA", "DUPLICATE_ACTION")
        try {
            val result = client.post(path) { payload(body, "test-token") }
            assertEquals(HttpStatusCode.Created, result.status)
            assertEquals("$path/$id", result.headers[HttpHeaders.Location])
            client.post(path) { payload(body, "test-token") }.checkError(HttpStatusCode.Conflict, "INGREDIENT_ID_CONFLICT")
        } finally {
            client.delete("$path/$id") { bearerAuth("test-token") }
        }
    }

    /** Проверяет полную замену, атомарность отказа и повторное удаление. */
    @Test
    fun updateAndDelete() = withCatalog {
        val id = Uuid.random()
        val url = "$path/$id"
        val update = """{"name":"Изменён","categoryCode":"HERB","allowedActions":["ADD"],"assetKey":null}"""
        /** Отправляет защищённый запрос полной замены тестовой записи. */
        suspend fun replace(body: String) = client.put(url) { payload(body, "test-token") }
        client.put(url) { payload(update, null) }.checkError(HttpStatusCode.Unauthorized, "UNAUTHORIZED")
        client.delete(url).checkError(HttpStatusCode.Unauthorized, "UNAUTHORIZED")
        for (method in listOf(HttpMethod.Put, HttpMethod.Delete)) {
            client.request("$path/not-a-uuid") { this.method = method; payload(update, "test-token") }
                .checkError(HttpStatusCode.BadRequest, "INVALID_REQUEST")
            val denied = client.request(url) { this.method = method; payload(update, "wrong") }
            denied.checkError(HttpStatusCode.Unauthorized, "UNAUTHORIZED")
            assertEquals("Bearer realm=\"admin\"", denied.headers[HttpHeaders.WWWAuthenticate])
        }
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
            assertEquals(JsonPrimitive(id.toString()), ingredient.getValue("id"))
            assertEquals(JsonPrimitive("Изменён"), ingredient.getValue("name"))
            assertEquals(ingredient, Json.parseToJsonElement(client.get(url).bodyAsText()).jsonObject)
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

    /** Выполняет генерацию с подменённым провайдером и проверяет ссылки на строки рецепта. */
    @Test
    fun generationSuccess() = withCatalog(enabled = true, provider = RecipeProvider { recipeDraft(it, "SHAKE") }) {
        val ids = catalogIds()
        val response = generate("""{"ingredientIds":$ids}""")
        assertEquals(HttpStatusCode.OK, response.status)
        assertNotNull(Uuid.parseOrNull(response.headers["X-Request-ID"].orEmpty()))
        val recipe = Json.parseToJsonElement(response.bodyAsText()).jsonObject
        val ingredients = recipe.getValue("ingredients").jsonArray.map { it.jsonObject }
        assertEquals(ids.toSet(), ingredients.map { it.getValue("catalogId") }.toSet())
        assertEquals(JsonPrimitive("GEMINI"), recipe["source"])
        val plan = recipe.getValue("plan").jsonObject
        assertEquals(JsonPrimitive("STRUCTURED"), plan["type"])
        val steps = plan.getValue("steps").jsonArray.map { it.jsonObject }
        assertEquals(ingredients.map { it.getValue("id") }.toSet(), steps.mapNotNull { it["recipeIngredientId"] }.toSet())
    }

    /** Проверяет новые записи через публичный GET и генерацию с фейковым провайдером. */
    @Test
    fun addsNewDrinksThroughAdminApi() = withCatalog(enabled = true, provider = RecipeProvider { recipeDraft(it, "BUILD") }) {
        val entries =
            listOf(
                Triple("3bcdc89b-ac82-4cf4-9ca0-9be86031b91e", "Лёд", "ADDITIVE"),
                Triple("9c89409f-c6e5-40b6-a926-d057bef67178", "Кола", "BASE"),
                Triple("5a650ae8-b302-41d9-a1f4-f299e6f8abc8", "Sprite", "BASE"),
            ).zip(listOf("ice", "cola", "sprite"))
        entries.forEach { (entry, key) ->
            val (id, name, category) = entry
            val body = """{"id":"$id","name":"$name","categoryCode":"$category","allowedActions":["ADD"],"assetKey":"$key"}"""
            client.post(path) { payload(body, null) }.checkError(HttpStatusCode.Unauthorized, "UNAUTHORIZED")
            client.post(path) { payload(body.replace("\"ADD\"", "\"MUDDLE\""), "test-token") }
                .checkError(HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_DATA")
            assertEquals(HttpStatusCode.Created, client.post(path) { payload(body, "test-token") }.status)
            client.post(path) { payload(body, "test-token") }.checkError(HttpStatusCode.Conflict, "INGREDIENT_ID_CONFLICT")
            val response = client.get("$path/$id")
            assertEquals(HttpStatusCode.OK, response.status)
            val item = Json.parseToJsonElement(response.bodyAsText()).jsonObject
            assertEquals(JsonPrimitive(key), item["assetKey"])
            assertEquals(JsonPrimitive(category), item.getValue("category").jsonObject["code"])
            assertEquals(JsonArray(listOf(JsonPrimitive("ADD"))), item["allowedActions"])
        }
        val page = Json.parseToJsonElement(client.get(path).bodyAsText()).jsonObject
        assertEquals(12, page.getValue("total").jsonPrimitive.int)
        val selected = JsonArray(entries.map { JsonPrimitive(it.first.first) })
        val response = generate("""{"ingredientIds":$selected}""")
        assertEquals(HttpStatusCode.OK, response.status)
        val recipe = Json.parseToJsonElement(response.bodyAsText()).jsonObject
        assertEquals(selected.toSet(), recipe.getValue("ingredients").jsonArray.map { it.jsonObject["catalogId"] }.toSet())
    }

    /** Проверяет разделение синтаксической ошибки, повторяющихся и неизвестных ID. */
    @Test
    fun generationSelectionErrors() = withCatalog(enabled = true) {
        val first = catalogIds().first()
        generate("""{"ingredientIds":["invalid",$first]}""").checkError(HttpStatusCode.BadRequest, "INVALID_REQUEST")
        generate("""{"ingredientIds":[$first,$first]}""").checkError(
            HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_SELECTION", "INVALID_COUNT")
        generate("""{"ingredientIds":[$first,"${Uuid.random()}"]}""").checkError(
            HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_SELECTION", "UNKNOWN_INGREDIENT")
    }

    /** Проверяет некорректный заголовок установки и границы количества выбранных UUID. */
    @Test
    fun generationInvalidInstallationAndBounds() = withCatalog(enabled = true) {
        generate("""{"ingredientIds":${catalogIds()}}""", installation = "invalid")
            .checkError(HttpStatusCode.BadRequest, "INVALID_REQUEST")
        for (count in listOf(1, 9)) {
            val ids = JsonArray(List(count) { JsonPrimitive(Uuid.random().toString()) })
            generate("""{"ingredientIds":$ids}""")
                .checkError(HttpStatusCode.UnprocessableEntity, "INVALID_INGREDIENT_SELECTION", "INVALID_COUNT")
        }
    }

    /** Сопоставляет невалидный результат, отказ провайдера и тайм-аут с контрактом API. */
    @Test
    fun generationProviderErrors() {
        val cases = listOf(
            Triple(HttpStatusCode.BadGateway, "INVALID_GENERATION_RESULT", RecipeProvider { recipeDraft(it).copy(steps = emptyList()) }),
            Triple(HttpStatusCode.ServiceUnavailable, "GENERATION_UNAVAILABLE", RecipeProvider { throw GenerationUnavailable() }),
            Triple(HttpStatusCode.GatewayTimeout, "GENERATION_TIMEOUT", RecipeProvider { throw GenerationTimeout() })
        )
        for ((status, code, provider) in cases) {
            withCatalog(enabled = true, provider = provider) {
                val response = generate("""{"ingredientIds":${catalogIds()}}""")
                response.checkError(status, code)
                assertNull(response.headers["Retry-After"])
            }
        }
    }

    /** Читает два действительных UUID из тестового каталога. */
    private suspend fun ApplicationTestBuilder.catalogIds() = JsonArray(
        Json.parseToJsonElement(client.get(path).bodyAsText()).jsonObject.getValue("items").jsonArray
            .take(2).map { it.jsonObject.getValue("id") }
    )

    /** Отправляет запрос с отдельным идентификатором установки. */
    private suspend fun ApplicationTestBuilder.generate(body: String, installation: String = Uuid.random().toString()) =
        client.post("/api/v1/generate") {
            header("X-Installation-ID", installation)
            payload(body, null)
        }
}
