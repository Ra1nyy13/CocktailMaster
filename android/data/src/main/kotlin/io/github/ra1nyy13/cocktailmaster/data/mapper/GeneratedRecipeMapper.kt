package io.github.ra1nyy13.cocktailmaster.data.mapper

import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.GeneratedRecipeDto
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.PreparationStepDto
import io.github.ra1nyy13.cocktailmaster.data.remote.network.expectPayload
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.MeasurementUnit
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource

internal fun GeneratedRecipeDto.toDomain(): CocktailRecipe =
    CocktailRecipe(
        id = id,
        name = name,
        source = RecipeSource.valueOf(source.name),
        sourceRecipeId = null,
        instructions = instructions,
        method = PreparationMethod.valueOf(method.name),
        ingredients =
            ingredients.map {
                expectPayload(it.quantity.amount.signum() > 0)
                RecipeIngredient(
                    id = it.id,
                    catalogId = it.catalogId,
                    name = it.name,
                    quantity = IngredientQuantity.Measured(it.quantity.amount, MeasurementUnit.valueOf(it.quantity.unit.name)),
                    origin = IngredientOrigin.IMPORTED,
                )
            },
        plan = PreparationPlan.StructuredPlan(plan.steps.map { it.toDomain() }),
        savedAt = null,
        imageUrl = null,
    )

private fun PreparationStepDto.toDomain(): PreparationStep =
    when (this) {
        is PreparationStepDto.IngredientStep -> PreparationStep.IngredientStep(recipeIngredientId, IngredientAction.valueOf(action.name))
        is PreparationStepDto.MixingStep -> PreparationStep.MixingStep(MixingMethod.valueOf(method.name))
    }
