package io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.error.invalidInput
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholFilter
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.SearchMode
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientOrigin
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.repository.CocktailCatalogRepository
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import io.github.ra1nyy13.cocktailmaster.domain.validation.RecipeValidator

// Направляет поисковый запрос во внешний каталог.
class SearchCocktailsUseCase(
    private val repository: CocktailCatalogRepository,
) {
    // Ищет по названию или одному ингредиенту после удаления краевых пробелов.
    suspend operator fun invoke(
        query: String,
        mode: SearchMode,
    ): DomainResult<List<CocktailPreview>> {
        val normalized = query.trim()
        if (normalized.isEmpty()) return invalidInput(InputValidationError.BlankQuery)
        return when (mode) {
            SearchMode.NAME -> repository.searchByName(normalized)
            SearchMode.INGREDIENT -> repository.searchByIngredient(normalized)
        }
    }
}

// Получает и проверяет подробности рецепта TheCocktailDB.
class GetExternalRecipeUseCase(
    private val repository: CocktailCatalogRepository,
    private val validator: RecipeValidator = RecipeValidator(),
) {
    // Читает и проверяет исходный снимок рецепта по непустому внешнему ID.
    suspend operator fun invoke(
        sourceRecipeId: String,
        filter: AlcoholFilter = AlcoholFilter.ALL,
    ): DomainResult<ImportedRecipe> {
        val id = sourceRecipeId.trim()
        if (id.isEmpty()) return invalidInput(InputValidationError.BlankExternalId)
        return when (val result = repository.getDetails(id, filter)) {
            is DomainResult.Failure -> result
            is DomainResult.Success -> {
                val recipe = result.data ?: return DomainResult.Failure(DomainError.NotFound)
                if (recipe.source != RecipeSource.THECOCKTAILDB || recipe.sourceRecipeId != id || recipe.savedAt != null ||
                    recipe.ingredients.any { it.origin != IngredientOrigin.IMPORTED } || validator.validateForImport(recipe).isNotEmpty()
                ) {
                    DomainResult.Failure(DomainError.InvalidResponse)
                } else {
                    DomainResult.Success(ImportedRecipe(recipe))
                }
            }
        }
    }
}

// Получает краткие карточки начальной подборки внешнего каталога.
class GetFeaturedCocktailsUseCase(
    private val repository: CocktailCatalogRepository,
) {
    // Возвращает начальную подборку или ошибку источника.
    suspend operator fun invoke(filter: AlcoholFilter = AlcoholFilter.ALL): DomainResult<List<CocktailPreview>> =
        repository.getFeatured(filter)
}
