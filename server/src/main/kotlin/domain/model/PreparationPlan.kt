package domain.model

import kotlin.uuid.Uuid

/** Сохраняет порядок шагов приготовления. */
data class PreparationPlan(val steps: List<PreparationStep>)

/** Шаг приготовления рецепта. */
sealed interface PreparationStep

/** Действие над строкой рецепта. */
data class IngredientStep(val recipeIngredientId: Uuid, val action: String) : PreparationStep

/** Смешивание по методу рецепта. */
data class MixingStep(val method: PreparationMethod) : PreparationStep
