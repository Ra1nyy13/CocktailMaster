package io.github.ra1nyy13.cocktailmaster.domain.model.recipe

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.sameMeasureAs
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.validation.RecipeValidator

/** Поля, которые редактор вправе менять. Метаданные сохранения берутся из исходного рецепта. */
data class RecipeEdits(
    val name: String,
    val instructions: String,
    val method: PreparationMethod?,
    val ingredients: List<RecipeIngredient>,
    val imageUrl: String?,
) {
    companion object {
        /** Копирует редактируемые поля из текущего снимка рецепта. */
        fun from(recipe: CocktailRecipe): RecipeEdits =
            RecipeEdits(recipe.name, recipe.instructions, recipe.method, recipe.ingredients, recipe.imageUrl)
    }
}

/** Проверенный снимок и признаки значимых изменений для редактора. */
data class RecipeEditResult(
    val recipe: CocktailRecipe,
    val changed: Boolean,
    val planInvalidated: Boolean,
    val shouldReviewInstructions: Boolean,
)

/** Подготавливает правки одинаково для локального рецепта и несохранённого внешнего результата. */
fun editRecipe(
    original: CocktailRecipe,
    edits: RecipeEdits,
    validator: RecipeValidator = RecipeValidator(),
): DomainResult<RecipeEditResult> {
    val edited =
        original.copy(
            name = edits.name,
            instructions = edits.instructions,
            method = edits.method,
            ingredients = edits.ingredients,
            imageUrl = edits.imageUrl,
        )
    val compositionChanged = !sameComposition(original.ingredients, edited.ingredients)
    val methodChanged = original.method != edited.method
    val planInvalidated = (compositionChanged || methodChanged) && original.plan is PreparationPlan.StructuredPlan
    val updated = if (planInvalidated) edited.copy(plan = PreparationPlan.SequentialPlan) else edited
    val issues = validator.validateForUpdate(original, updated)
    if (issues.isNotEmpty()) return DomainResult.Failure(DomainError.Validation(issues))

    val changed =
        compositionChanged || methodChanged || original.name != updated.name ||
            original.instructions != updated.instructions || original.imageUrl != updated.imageUrl
    return DomainResult.Success(RecipeEditResult(if (changed) updated else original, changed, planInvalidated, compositionChanged))
}

private fun sameComposition(
    before: List<RecipeIngredient>,
    after: List<RecipeIngredient>,
): Boolean =
    before.size == after.size &&
        before.indices.all { index ->
            val left = before[index]
            val right = after[index]
            InternalId.canonical(left.id) == InternalId.canonical(right.id) &&
                left.catalogId?.let(InternalId::canonical) == right.catalogId?.let(InternalId::canonical) &&
                left.name == right.name && left.origin == right.origin && left.quantity.sameMeasureAs(right.quantity)
        }
