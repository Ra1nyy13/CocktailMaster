package io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CreateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeEdits
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.repository.SavedRecipeRepository
import io.github.ra1nyy13.cocktailmaster.domain.validation.RecipeValidator
import java.time.Clock

/** Сохраняет готовый результат генерации или импорта только по явной команде пользователя. */
class AddToFavoritesUseCase(
    private val repository: SavedRecipeRepository,
    private val clock: Clock = Clock.systemUTC(),
    private val validator: RecipeValidator = RecipeValidator(),
) {
    /** Создаёт локальную копию либо возвращает существующую запись со всеми правками. */
    suspend operator fun invoke(recipe: CocktailRecipe): DomainResult<CreateRecipeResult> {
        val issues = validator.validateForImport(recipe)
        if (issues.isNotEmpty()) return DomainResult.Failure(DomainError.Validation(issues))
        return repository.createIfAbsent(recipe.copy(savedAt = clock.millis()))
    }
}

/** Создаёт пользовательский рецепт со стабильным идентификатором формы. */
class CreateRecipeUseCase(
    private val repository: SavedRecipeRepository,
    private val clock: Clock = Clock.systemUTC(),
    private val generateId: () -> String = InternalId::generate,
    private val validator: RecipeValidator = RecipeValidator(),
) {
    /** Выделяет идентификатор при открытии новой формы или добавлении новой строки состава. */
    fun newDraftId(): String = generateId()

    /** Сохраняет ручной рецепт. При повторах сохранения формы используется тот же [id]. */
    suspend operator fun invoke(
        id: String,
        edits: RecipeEdits,
    ): DomainResult<CreateRecipeResult> {
        val draft =
            CocktailRecipe(
                id = id,
                name = edits.name,
                source = RecipeSource.MANUAL,
                sourceRecipeId = null,
                instructions = edits.instructions,
                method = edits.method,
                ingredients = edits.ingredients,
                plan = PreparationPlan.SequentialPlan,
                savedAt = null,
                imageUrl = edits.imageUrl,
            )
        val issues = validator.validateForManualCreation(draft)
        if (issues.isNotEmpty()) return DomainResult.Failure(DomainError.Validation(issues))
        return repository.createIfAbsent(draft.copy(savedAt = clock.millis()))
    }
}
