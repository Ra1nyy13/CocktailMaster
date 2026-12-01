package integration.gemini

import kotlinx.serialization.Serializable

/** JSON-черновик, запрошенный у Gemini. */
@Serializable
internal data class GeminiRecipe(
    val name: String,
    val instructions: String,
    val method: String,
    val ingredients: List<GeminiIngredient>,
    val steps: List<GeminiStep>
)

/** Строка количества в ответе модели. */
@Serializable
internal data class GeminiIngredient(val catalogId: String, val amount: Double, val unit: String)

/** Варианты шага модели используют общий JSON-объект. */
@Serializable
internal data class GeminiStep(
    val type: String,
    val catalogId: String? = null,
    val action: String? = null,
    val method: String? = null
)
