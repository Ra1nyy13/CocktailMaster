package integration.gemini

import domain.error.InvalidGenerationResult
import kotlinx.coroutines.CancellationException
import domain.model.DraftIngredient
import domain.model.DraftStep
import domain.model.RecipeDraft
import kotlinx.serialization.json.*

/** Извлекает структурированный черновик из завершённого ответа Gemini. */
internal fun decodeGeminiRecipe(body: String): RecipeDraft {
    try {
        val candidate = Json.parseToJsonElement(body).jsonObject.getValue("candidates").jsonArray.first().jsonObject
        require(candidate["finishReason"]?.jsonPrimitive?.content == "STOP")
        val parts = candidate.getValue("content").jsonObject.getValue("parts").jsonArray
        val raw = parts.filter { it.jsonObject["thought"]?.jsonPrimitive?.booleanOrNull != true }
            .joinToString("") { it.jsonObject.getValue("text").jsonPrimitive.content }
        val recipe = Json.decodeFromString<GeminiRecipe>(raw)
        return RecipeDraft(
            recipe.name, recipe.instructions, recipe.method,
            recipe.ingredients.map { DraftIngredient(it.catalogId, it.amount, it.unit) },
            recipe.steps.map { DraftStep(it.type, it.catalogId, it.action, it.method) }
        )
    } catch (_: IllegalArgumentException) {
        throw InvalidGenerationResult()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: IllegalStateException) {
        throw InvalidGenerationResult()
    } catch (_: NoSuchElementException) {
        throw InvalidGenerationResult()
    }
}
