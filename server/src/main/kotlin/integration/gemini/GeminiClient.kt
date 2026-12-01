package integration.gemini

import domain.error.GenerationTimeout
import domain.error.GenerationUnavailable
import domain.model.CatalogIngredient
import kotlinx.coroutines.future.await
import domain.model.RecipeDraft
import service.RecipeProvider
import kotlinx.serialization.json.*
import java.net.URI
import java.net.http.*
import java.time.Duration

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
    override suspend fun generate(selected: List<CatalogIngredient>): RecipeDraft {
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
        } catch (e: HttpTimeoutException) { throw GenerationTimeout() }
          catch (e: java.io.IOException) { throw GenerationUnavailable() }
        org.slf4j.LoggerFactory.getLogger(GeminiClient::class.java)
            .info("Gemini HTTP status={}", response.statusCode())
        if (response.statusCode() !in 200..299) throw GenerationUnavailable()
        return decodeGeminiRecipe(response.body())
    }
}
