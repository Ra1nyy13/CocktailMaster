package io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.error.invalidInput
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.DeleteRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeEdits
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeWriteStatus
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.UpdateRecipeResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.editRecipe
import io.github.ra1nyy13.cocktailmaster.domain.repository.SavedRecipeRepository
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import io.github.ra1nyy13.cocktailmaster.domain.validation.RecipeValidator

/** Обновляет только существующий локальный рецепт по исходному снимку. */
class UpdateRecipeUseCase(
    private val repository: SavedRecipeRepository,
    private val validator: RecipeValidator = RecipeValidator(),
) {
    /**
     * Проверяет правки и атомарно записывает их, пока исходный снимок редактора актуален.
     *
     * @param original Сохранённый рецепт, загруженный при открытии или обновлении формы.
     * @param edits Изменения, сделанные на основе этого снимка.
     */
    suspend operator fun invoke(
        original: CocktailRecipe,
        edits: RecipeEdits,
    ): DomainResult<UpdateRecipeResult> {
        val key = InternalId.canonical(original.id) ?: return invalidInput(InputValidationError.InvalidInternalId)
        val current =
            when (val read = repository.getById(key)) {
                is DomainResult.Failure -> return read
                is DomainResult.Success -> read.data ?: return DomainResult.Failure(DomainError.NotFound)
            }
        if (current != original) return DomainResult.Failure(DomainError.WriteConflict)
        val edit =
            when (val validation = editRecipe(original, edits, validator)) {
                is DomainResult.Failure -> return validation
                is DomainResult.Success -> validation.data
            }
        if (!edit.changed) return DomainResult.Success(UpdateRecipeResult.Unchanged(original))
        return when (val write = repository.update(edit.recipe, expected = original)) {
            is DomainResult.Failure -> write
            is DomainResult.Success ->
                when (write.data) {
                    RecipeWriteStatus.UPDATED -> DomainResult.Success(UpdateRecipeResult.Updated(edit))
                    RecipeWriteStatus.MISSING -> DomainResult.Failure(DomainError.NotFound)
                    RecipeWriteStatus.CONFLICT -> DomainResult.Failure(DomainError.WriteConflict)
                }
        }
    }
}

/** Удаляет одну запись из локальной коллекции. */
class DeleteRecipeUseCase(
    private val repository: SavedRecipeRepository,
) {
    /** Удаляет по UUID и отличает выполненное удаление от уже отсутствующей записи. */
    suspend operator fun invoke(id: String): DomainResult<DeleteRecipeResult> {
        val key = InternalId.canonical(id) ?: return invalidInput(InputValidationError.InvalidInternalId)
        return when (val result = repository.deleteById(key)) {
            is DomainResult.Failure -> result
            is DomainResult.Success ->
                DomainResult.Success(if (result.data) DeleteRecipeResult.DELETED else DeleteRecipeResult.ALREADY_ABSENT)
        }
    }
}
