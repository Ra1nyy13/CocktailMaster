package service

import application.generationTimeout
import application.invalidResult
import application.unavailable
import domain.model.CatalogIngredient
import kotlinx.coroutines.future.await
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.net.URI
import java.net.http.*
import java.time.Duration
import kotlin.uuid.Uuid

/** HTTPS-клиент Gemini. Секрет передаётся только в заголовке. */
class GeminiClient(
    private val key: String,
    model: String,
    private val endpoint: URI = URI.create("https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent"),
    private val timeout: Duration = Duration.ofSeconds(45)
) : RecipeProvider {
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()
    private val schema = Json.parseToJsonElement(requireNotNull(javaClass.getResource("/recipe-schema.json")).readText())

    /** Отправляет один запрос и классифицирует ошибки транспорта отдельно от ошибок содержимого. */
    override suspend fun recipe(selected: List<CatalogIngredient>): JsonObject {
        val catalog = selected.map { item -> buildJsonObject {
            put("id", item.id.toString())
            put("name", item.name)
            put("actions", JsonArray(item.allowedActions.map(::JsonPrimitive)))
        } }
        val prompt = "Составь рецепт на русском. Используй минимум два из перечисленных ингредиентов. " +
            "Для каждого ровно один ADD, только разрешённые действия. Для SHAKE/STIR добавь шаг MIXING " +
            "с тем же методом, для BUILD пропусти MIXING. В шагах INGREDIENT укажи catalogId и action. Каталог: $catalog"
        val body = buildJsonObject {
            putJsonArray("contents") { addJsonObject { putJsonArray("parts") { addJsonObject { put("text", prompt) } } } }
            putJsonObject("generationConfig") {
                put("responseMimeType", "application/json")
                put("responseSchema", schema)
                put("maxOutputTokens", 4096)
            }
        }
        val request = HttpRequest.newBuilder(endpoint).timeout(timeout)
            .header("Content-Type", "application/json").header("x-goog-api-key", key)
            .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build()
        val response = try {
            http.sendAsync(request, HttpResponse.BodyHandlers.ofString()).await()
        } catch (e: HttpTimeoutException) { generationTimeout() }
          catch (e: java.io.IOException) { unavailable() }
        org.slf4j.LoggerFactory.getLogger(GeminiClient::class.java)
            .info("Gemini HTTP status={}", response.statusCode())
        if (response.statusCode() !in 200..299) unavailable()
        try {
            val candidate = Json.parseToJsonElement(response.body()).jsonObject["candidates"]!!.jsonArray.first().jsonObject
            require(candidate["finishReason"]?.jsonPrimitive?.content == "STOP")
            val parts = candidate["content"]!!.jsonObject["parts"]!!.jsonArray
            val raw = parts.filter { it.jsonObject["thought"]?.jsonPrimitive?.booleanOrNull != true }
                .joinToString("") { it.jsonObject.getValue("text").jsonPrimitive.content }
            return Json.decodeFromString<Draft>(raw).validated(selected)
        } catch (e: RuntimeException) {
            invalidResult()
        }
    }
}

/** Строка ингредиента, предложенная моделью. */
@Serializable
private data class Portion(val catalogId: String, val amount: Double, val unit: String)

/** Шаг модели до присвоения локальных идентификаторов. */
@Serializable
private data class Step(val type: String, val catalogId: String? = null, val action: String? = null, val method: String? = null)

/** Промежуточный рецепт, который сервер проверяет перед выдачей. */
@Serializable
private data class Draft(val name: String, val instructions: String, val method: String, val ingredients: List<Portion>, val steps: List<Step>) {
    /** Проверяет ссылки и действия, подставляет имена из БД и создаёт UUID строк. */
    fun validated(selected: List<CatalogIngredient>): JsonObject {
        require(name.isNotBlank() && instructions.isNotBlank() && method in setOf("BUILD","STIR","SHAKE"))
        val catalog = selected.associateBy { it.id.toString() }
        val rows = ingredients.associate { it.catalogId to Uuid.random().toString() }
        require(rows.size in 2..8 && rows.size == ingredients.size)
        val portions = ingredients.map { item ->
            require(item.amount.isFinite() && item.amount > 0 && item.unit in setOf("ML","L","G","PCS"))
            buildJsonObject {
                put("id", rows.getValue(item.catalogId))
                put("catalogId", item.catalogId)
                put("name", catalog.getValue(item.catalogId).name)
                putJsonObject("quantity") { put("amount", item.amount); put("unit", item.unit) }
            }
        }
        val added = mutableSetOf<String>()
        var mixed = false
        val plan = steps.map { step -> buildJsonObject {
            put("type", step.type)
            when (step.type) {
                "MIXING" -> {
                    require(method != "BUILD" && step.method == method && step.action == null && step.catalogId == null)
                    mixed = true
                    put("method", method)
                }
                "INGREDIENT" -> {
                    val id = requireNotNull(step.catalogId)
                    require(step.method == null && step.action in catalog.getValue(id).allowedActions)
                    if (step.action == "ADD") require(added.add(id))
                    put("recipeIngredientId", rows.getValue(id))
                    put("action", step.action)
                }
                else -> error("Неизвестный тип шага")
            }
        } }
        require(added == rows.keys && (method == "BUILD" || mixed))
        return buildJsonObject {
            put("id", Uuid.random().toString())
            put("source","GEMINI")
            put("name",name)
            put("instructions",instructions)
            put("method",method)
            put("ingredients", JsonArray(portions))
            putJsonObject("plan") { put("type","STRUCTURED"); put("steps",JsonArray(plan)) }
        }
    }
}
