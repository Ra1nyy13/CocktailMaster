package domain.model

import kotlin.uuid.Uuid

/** Проверенный рецепт с серверным идентификатором. */
data class GeneratedRecipe(
    val id: Uuid,
    val name: String,
    val instructions: String,
    val method: PreparationMethod,
    val ingredients: List<RecipeIngredient>,
    val plan: PreparationPlan
)
