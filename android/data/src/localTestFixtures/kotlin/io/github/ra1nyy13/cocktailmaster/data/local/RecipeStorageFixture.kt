package io.github.ra1nyy13.cocktailmaster.data.local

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

internal fun storedId(number: Int): String = "1234ABCD-1234-4321-8765-" + number.toString(16).padStart(12, '0')

internal fun storedSample(
    source: RecipeSource = RecipeSource.MANUAL,
    id: String = storedId(1),
    externalId: String = "Drink-ID",
    savedAt: Long? = 100L,
): CocktailRecipe {
    val first = storedId(10)
    val second = storedId(11)
    val origin = if (source == RecipeSource.MANUAL) IngredientOrigin.USER_ADDED else IngredientOrigin.IMPORTED
    val external = source == RecipeSource.THECOCKTAILDB
    return CocktailRecipe(
        id = id,
        name = "Коктейль",
        source = source,
        sourceRecipeId = externalId.takeIf { external },
        instructions = "Смешать",
        method = PreparationMethod.STIR.takeUnless { external },
        ingredients =
            listOf(
                RecipeIngredient(
                    first,
                    storedId(20).takeUnless { external },
                    "Сироп",
                    if (external) IngredientQuantity.OriginalText(" 1/2 oz ") else measured("30.00"),
                    origin,
                ),
                RecipeIngredient(
                    second,
                    storedId(21).takeUnless { external },
                    "Сок",
                    if (external) IngredientQuantity.Unknown else measured("1E+3"),
                    origin,
                ),
            ),
        plan =
            if (source == RecipeSource.GEMINI) {
                PreparationPlan.StructuredPlan(
                    listOf(
                        PreparationStep.IngredientStep(second.lowercase(), IngredientAction.ADD),
                        PreparationStep.IngredientStep(first, IngredientAction.ADD),
                        PreparationStep.MixingStep(MixingMethod.STIR),
                    ),
                )
            } else {
                PreparationPlan.SequentialPlan
            },
        savedAt = savedAt,
        imageUrl = "https://example.test/recipe.jpg",
    )
}

internal fun measured(amount: String): IngredientQuantity.Measured = IngredientQuantity.Measured(amount.toBigDecimal(), MeasurementUnit.ML)
