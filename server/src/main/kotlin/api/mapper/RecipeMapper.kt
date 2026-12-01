package api.mapper

import api.dto.*
import domain.model.GeneratedRecipe
import domain.model.IngredientStep
import domain.model.MixingStep

/** Отображает проверенный рецепт в публичный контракт API. */
fun GeneratedRecipe.toResponse(): RecipeResponse = RecipeResponse(
    id.toString(), "GEMINI", name, instructions, method.name,
    ingredients.map {
        RecipeIngredientResponse(it.id.toString(), it.catalogId.toString(), it.name, QuantityResponse(it.quantity.amount, it.quantity.unit.name))
    },
    PreparationPlanResponse("STRUCTURED", plan.steps.map {
        when (it) {
            is IngredientStep -> IngredientStepResponse(it.recipeIngredientId.toString(), it.action)
            is MixingStep -> MixingStepResponse(it.method.name)
        }
    })
)
