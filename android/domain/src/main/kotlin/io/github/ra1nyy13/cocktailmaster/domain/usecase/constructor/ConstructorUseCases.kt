package io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.domain.repository.IngredientCatalogRepository
import io.github.ra1nyy13.cocktailmaster.domain.repository.RecipeGenerationRepository
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import io.github.ra1nyy13.cocktailmaster.domain.validation.RecipeValidator

/** Читает полный справочник продуктов конструктора. */
class GetIngredientsUseCase(
    private val repository: IngredientCatalogRepository,
) {
    /** Возвращает каталог, включая допустимый пустой список, либо ошибку чтения. */
    suspend operator fun invoke(): DomainResult<List<CatalogIngredient>> = repository.getAll()
}

/** Проверяет выбор и полученный от сервера рецепт для предварительного просмотра. */
class GenerateRecipeUseCase(
    private val repository: RecipeGenerationRepository,
    private val validator: RecipeValidator = RecipeValidator(),
) {
    /** Возвращает исходный снимок генерации по двум–восьми уникальным внутренним UUID. */
    suspend operator fun invoke(ingredientIds: List<String>): DomainResult<ImportedRecipe> {
        val ids = linkedSetOf<String>()
        val issues =
            buildList {
                if (ingredientIds.size !in 2..8) add(InputValidationError.InvalidSelectionSize(ingredientIds.size))
                ingredientIds.forEachIndexed { index, value ->
                    val id = InternalId.canonical(value)
                    when {
                        id == null -> add(InputValidationError.InvalidSelectedId(index))
                        !ids.add(id) -> add(InputValidationError.DuplicateSelectedId(index))
                    }
                }
            }
        if (issues.isNotEmpty()) return DomainResult.Failure(DomainError.Validation(issues))
        return when (val result = repository.generate(ids.toList())) {
            is DomainResult.Failure -> result
            is DomainResult.Success -> {
                if (validator.validateGenerated(result.data, ids).isNotEmpty()) {
                    DomainResult.Failure(DomainError.InvalidResponse)
                } else {
                    DomainResult.Success(ImportedRecipe(result.data))
                }
            }
        }
    }
}
