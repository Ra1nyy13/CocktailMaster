package api.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** JSON-представление проверенного рецепта. */
@Serializable
data class RecipeResponse(
    val id: String,
    val source: String,
    val name: String,
    val instructions: String,
    val method: String,
    val ingredients: List<RecipeIngredientResponse>,
    val plan: PreparationPlanResponse
)

/** Строка рецепта со ссылкой на каталог. */
@Serializable
data class RecipeIngredientResponse(val id: String, val catalogId: String, val name: String, val quantity: QuantityResponse)

/** Количество ингредиента в единицах API. */
@Serializable
data class QuantityResponse(val amount: Double, val unit: String)

/** Структурированный план приготовления. */
@Serializable
data class PreparationPlanResponse(val type: String, val steps: List<PreparationStepResponse>)

/** Шаг, сериализуемый с полем-дискриминатором type. */
@Serializable
sealed interface PreparationStepResponse

/** Передаёт только ссылку и действие. */
@Serializable
@SerialName("INGREDIENT")
data class IngredientStepResponse(val recipeIngredientId: String, val action: String) : PreparationStepResponse

/** Передаёт только метод смешивания. */
@Serializable
@SerialName("MIXING")
data class MixingStepResponse(val method: String) : PreparationStepResponse
