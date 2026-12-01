package domain.model

/** Строка ингредиента, предложенная моделью. */
data class DraftIngredient(val catalogId: String, val amount: Double, val unit: String)

/** Шаг модели до присвоения локальных идентификаторов. */
data class DraftStep(val type: String, val catalogId: String? = null, val action: String? = null, val method: String? = null)

/** Промежуточный рецепт, который сервер проверяет перед выдачей. */
data class RecipeDraft(val name: String, val instructions: String, val method: String, val ingredients: List<DraftIngredient>, val steps: List<DraftStep>)
