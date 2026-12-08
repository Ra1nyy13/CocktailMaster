package io.github.ra1nyy13.cocktailmaster.domain.usecase.favorites

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.error.invalidInput
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.repository.SavedRecipeRepository
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import kotlinx.coroutines.flow.Flow

/** Наблюдает отсортированные снимки избранного из локального хранилища. */
class ObserveFavoritesUseCase(
    private val repository: SavedRecipeRepository,
) {
    /** Передаёт список от новых к старым, включая пустой список и типизированные ошибки. */
    operator fun invoke(): Flow<DomainResult<List<CocktailRecipe>>> = repository.observeAll()
}

/** Читает одну сохранённую запись без обращения к внешнему каталогу. */
class GetSavedRecipeUseCase(
    private val repository: SavedRecipeRepository,
) {
    /** Возвращает рецепт по внутреннему UUID либо сообщает об отсутствии или ошибке чтения. */
    suspend operator fun invoke(id: String): DomainResult<CocktailRecipe> {
        val key = InternalId.canonical(id) ?: return invalidInput(InputValidationError.InvalidInternalId)
        return when (val result = repository.getById(key)) {
            is DomainResult.Failure -> result
            is DomainResult.Success -> {
                val recipe = result.data ?: return DomainResult.Failure(DomainError.NotFound)
                DomainResult.Success(recipe)
            }
        }
    }
}

/** Находит локальную копию оригинала TheCocktailDB по стабильному внешнему идентификатору. */
class FindSavedExternalRecipeUseCase(
    private val repository: SavedRecipeRepository,
) {
    /** Возвращает текущую копию, её отсутствие либо ошибку чтения. */
    suspend operator fun invoke(sourceRecipeId: String): DomainResult<CocktailRecipe?> {
        val id = sourceRecipeId.trim()
        if (id.isEmpty()) return invalidInput(InputValidationError.BlankExternalId)
        return repository.findBySourceId(RecipeSource.THECOCKTAILDB, id)
    }
}
