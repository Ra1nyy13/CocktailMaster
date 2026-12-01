package service.model

import kotlinx.serialization.Serializable

/** Строка ингредиента, предложенная моделью. */
@Serializable
data class DraftIngredient(val catalogId: String, val amount: Double, val unit: String)

/** Шаг модели до присвоения локальных идентификаторов. */
@Serializable
data class DraftStep(val type: String, val catalogId: String? = null, val action: String? = null, val method: String? = null)

/** Промежуточный рецепт, который сервер проверяет перед выдачей. */
@Serializable
data class RecipeDraft(val name: String, val instructions: String, val method: String, val ingredients: List<DraftIngredient>, val steps: List<DraftStep>)
