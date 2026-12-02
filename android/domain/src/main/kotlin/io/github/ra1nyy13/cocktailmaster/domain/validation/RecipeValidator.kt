package io.github.ra1nyy13.cocktailmaster.domain.validation

import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientQuantity
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.RecipeIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.validation.RecipeValidationError.IdField

/** Собирает ошибки рецепта с учётом происхождения и выполняемой операции. */
class RecipeValidator {
    /** Проверяет новый ручной рецепт с известным методом и числовыми мерами. */
    fun validateForManualCreation(recipe: CocktailRecipe): List<RecipeValidationError> =
        buildList {
            addAll(validateCommon(recipe))
            if (recipe.source != RecipeSource.MANUAL) add(RecipeValidationError.InvalidSource)
            if (recipe.sourceRecipeId != null) add(RecipeValidationError.InvalidSourceRecipeId)
            if (recipe.plan != PreparationPlan.SequentialPlan) add(RecipeValidationError.InvalidPreparationPlan)
            recipe.ingredients.forEachIndexed { index, row ->
                if (row.origin != IngredientOrigin.USER_ADDED) add(RecipeValidationError.InvalidIngredientOrigin(index))
            }
        }

    /** Проверяет готовый внешний рецепт, включая отредактированный результат Gemini. */
    fun validateForImport(recipe: CocktailRecipe): List<RecipeValidationError> =
        buildList {
            addAll(validateCommon(recipe))
            if (recipe.source == RecipeSource.MANUAL) add(RecipeValidationError.InvalidSource)
            if (recipe.source == RecipeSource.GEMINI && recipe.plan is PreparationPlan.StructuredPlan) {
                addAll(validateOriginalGeneration(recipe))
            }
        }

    /** Проверяет строгий контракт оригинального ответа генерации и принадлежность выбранному набору. */
    fun validateGenerated(
        recipe: CocktailRecipe,
        selected: Set<String>,
    ): List<RecipeValidationError> =
        buildList {
            addAll(validateCommon(recipe))
            if (recipe.source != RecipeSource.GEMINI) add(RecipeValidationError.InvalidSource)
            if (recipe.plan !is PreparationPlan.StructuredPlan) add(RecipeValidationError.InvalidPreparationPlan)
            addAll(validateOriginalGeneration(recipe))
            if (recipe.savedAt != null || recipe.ingredients.any { catalogKey(it) !in selected }) {
                add(RecipeValidationError.InvalidGeneratedIngredients)
            }
        }

    /** Проверяет обновление относительно исходного снимка и исключает подмену происхождения. */
    fun validateForUpdate(
        original: CocktailRecipe,
        edited: CocktailRecipe,
    ): List<RecipeValidationError> =
        buildList {
            addAll(validateCommon(edited))
            if (original.id != edited.id || original.savedAt != edited.savedAt) add(RecipeValidationError.ImmutableMetadata)
            if (original.source != edited.source) add(RecipeValidationError.InvalidSource)
            if (original.sourceRecipeId != edited.sourceRecipeId) add(RecipeValidationError.InvalidSourceRecipeId)
            val before = original.ingredients.associateBy { InternalId.canonical(it.id) }
            edited.ingredients.forEachIndexed { index, row ->
                val previous = before[InternalId.canonical(row.id)]
                if (previous == null) {
                    if (row.origin != IngredientOrigin.USER_ADDED) {
                        add(RecipeValidationError.InvalidIngredientOrigin(index))
                        if (row.quantity !is IngredientQuantity.Measured && edited.source == RecipeSource.THECOCKTAILDB) {
                            add(RecipeValidationError.QuantityRequired(index))
                        }
                    }
                } else {
                    if (row.origin != previous.origin || row.name != previous.name || catalogKey(row) != catalogKey(previous)) {
                        add(RecipeValidationError.InvalidIngredientOrigin(index))
                    }
                    if (row.origin == IngredientOrigin.IMPORTED && row.quantity !is IngredientQuantity.Measured &&
                        row.quantity != previous.quantity && edited.source == RecipeSource.THECOCKTAILDB
                    ) {
                        add(RecipeValidationError.QuantityRequired(index))
                    }
                }
            }
        }

    /** Проверяет идентичность строк и действительность структурированных шагов. */
    fun validatePreparation(recipe: CocktailRecipe): List<RecipeValidationError> =
        buildList {
            if (recipe.ingredients.size < 2) add(RecipeValidationError.NotEnoughIngredients)
            addAll(validateRowIds(recipe.ingredients))
            if (recipe.plan is PreparationPlan.StructuredPlan && !validStructuredPlan(recipe, recipe.plan)) {
                add(RecipeValidationError.InvalidPreparationPlan)
            }
        }

    private fun validateCommon(recipe: CocktailRecipe): List<RecipeValidationError> =
        buildList {
            if (InternalId.canonical(recipe.id) == null) add(RecipeValidationError.InvalidId(IdField.RECIPE))
            if (recipe.name.isBlank()) add(RecipeValidationError.EmptyRecipeName)
            if (recipe.instructions.isBlank()) add(RecipeValidationError.EmptyInstructions)
            if (recipe.source != RecipeSource.THECOCKTAILDB &&
                recipe.method == null
            ) {
                add(RecipeValidationError.PreparationMethodRequired)
            }
            if (recipe.source == RecipeSource.THECOCKTAILDB && recipe.sourceRecipeId.isNullOrBlank()) {
                add(RecipeValidationError.InvalidSourceRecipeId)
            }
            addAll(validatePreparation(recipe))
            if (recipe.source != RecipeSource.GEMINI && recipe.plan is PreparationPlan.StructuredPlan &&
                RecipeValidationError.InvalidPreparationPlan !in this
            ) {
                add(RecipeValidationError.InvalidPreparationPlan)
            }
            recipe.ingredients.forEachIndexed { index, row ->
                if (row.name.isBlank()) add(RecipeValidationError.EmptyIngredientName(index))
                if (row.catalogId != null && catalogKey(row) == null) add(RecipeValidationError.InvalidId(IdField.CATALOG, index))
                when (val quantity = row.quantity) {
                    is IngredientQuantity.Measured -> if (quantity.amount.signum() <= 0) add(RecipeValidationError.InvalidQuantity(index))
                    is IngredientQuantity.OriginalText -> if (quantity.text.isBlank()) add(RecipeValidationError.InvalidQuantity(index))
                    IngredientQuantity.Unknown -> Unit
                }
                if (row.quantity !is IngredientQuantity.Measured &&
                    (recipe.source != RecipeSource.THECOCKTAILDB || row.origin == IngredientOrigin.USER_ADDED)
                ) {
                    add(RecipeValidationError.QuantityRequired(index))
                }
            }
        }

    private fun validateRowIds(rows: List<RecipeIngredient>): List<RecipeValidationError> =
        buildList {
            val seen = mutableSetOf<String>()
            rows.forEachIndexed { index, row ->
                val id = InternalId.canonical(row.id)
                when {
                    id == null -> add(RecipeValidationError.InvalidId(IdField.INGREDIENT, index))
                    !seen.add(id) -> add(RecipeValidationError.DuplicateIngredientId(index))
                }
            }
        }

    private fun validateOriginalGeneration(recipe: CocktailRecipe): List<RecipeValidationError> =
        buildList {
            val catalogIds = recipe.ingredients.map(::catalogKey)
            if (catalogIds.size !in 2..8 || null in catalogIds || catalogIds.toSet().size != catalogIds.size) {
                add(RecipeValidationError.InvalidGeneratedIngredients)
            }
            if (recipe.sourceRecipeId != null) add(RecipeValidationError.InvalidSourceRecipeId)
            recipe.ingredients.forEachIndexed { index, row ->
                if (row.origin != IngredientOrigin.IMPORTED) add(RecipeValidationError.InvalidIngredientOrigin(index))
            }
        }

    private fun validStructuredPlan(
        recipe: CocktailRecipe,
        plan: PreparationPlan.StructuredPlan,
    ): Boolean {
        val method = recipe.method ?: return false
        if (plan.steps.isEmpty()) return false
        val ids = recipe.ingredients.mapNotNull { InternalId.canonical(it.id) }.toSet()
        val added = mutableSetOf<String>()
        var mixed = false
        for (step in plan.steps) {
            when (step) {
                is PreparationStep.IngredientStep -> {
                    val id = InternalId.canonical(step.recipeIngredientId) ?: return false
                    if (id !in ids || (step.action == IngredientAction.ADD && !added.add(id))) return false
                }
                is PreparationStep.MixingStep -> {
                    if (method == PreparationMethod.BUILD || step.method.name != method.name) return false
                    mixed = true
                }
            }
        }
        return added == ids && (method == PreparationMethod.BUILD || mixed)
    }

    private fun catalogKey(row: RecipeIngredient): String? = row.catalogId?.let(InternalId::canonical)
}
