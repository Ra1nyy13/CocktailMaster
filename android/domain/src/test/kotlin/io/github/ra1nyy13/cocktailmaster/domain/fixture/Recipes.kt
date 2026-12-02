package io.github.ra1nyy13.cocktailmaster.domain.fixture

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
import java.math.BigDecimal

internal fun id(n: Int): String = "abcdef00-0000-0000-0000-" + n.toString().padStart(12, '0')

internal fun row(
    n: Int,
    catalogId: String? = null,
    origin: IngredientOrigin = IngredientOrigin.USER_ADDED,
): RecipeIngredient = RecipeIngredient(id(n), catalogId, "Ингредиент $n", amount(), origin)

internal fun amount(value: String = "30"): IngredientQuantity.Measured = IngredientQuantity.Measured(BigDecimal(value), MeasurementUnit.ML)

internal fun manual(
    n: Int = 1,
    sourceRecipeId: String? = null,
    identifier: String = id(n),
): CocktailRecipe =
    CocktailRecipe(
        identifier,
        "Рецепт",
        RecipeSource.MANUAL,
        sourceRecipeId,
        "Смешать",
        PreparationMethod.BUILD,
        listOf(row(10), row(11)),
        PreparationPlan.SequentialPlan,
        null,
        null,
    )

internal fun external(
    externalId: String = "10285",
    n: Int = 2,
): CocktailRecipe =
    CocktailRecipe(
        id(n),
        "Внешний рецепт",
        RecipeSource.THECOCKTAILDB,
        externalId,
        "Смешать",
        null,
        listOf(
            row(10, origin = IngredientOrigin.IMPORTED).copy(quantity = IngredientQuantity.Unknown),
            row(11, origin = IngredientOrigin.IMPORTED).copy(quantity = IngredientQuantity.OriginalText("1 dash")),
        ),
        PreparationPlan.SequentialPlan,
        null,
        "https://example.test/recipe.png",
    )

internal fun generated(
    n: Int = 3,
    size: Int = 2,
    sourceRecipeId: String? = null,
): CocktailRecipe {
    val rows = List(size) { offset -> row(10 + offset, id(100 + offset), IngredientOrigin.IMPORTED) }
    val steps = rows.map { PreparationStep.IngredientStep(it.id, IngredientAction.ADD) }
    return CocktailRecipe(
        id(n),
        "Рецепт Gemini",
        RecipeSource.GEMINI,
        sourceRecipeId,
        "Встряхнуть",
        PreparationMethod.SHAKE,
        rows,
        PreparationPlan.StructuredPlan(steps + PreparationStep.MixingStep(MixingMethod.SHAKE)),
        null,
        null,
    )
}
