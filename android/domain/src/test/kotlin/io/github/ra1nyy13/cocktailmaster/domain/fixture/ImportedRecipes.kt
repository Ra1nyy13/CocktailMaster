package io.github.ra1nyy13.cocktailmaster.domain.fixture

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.fake.FakeCocktailCatalog
import io.github.ra1nyy13.cocktailmaster.domain.fake.FakeGeneration
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetExternalRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GenerateRecipeUseCase
import kotlin.test.assertIs

internal suspend fun loadImport(recipe: CocktailRecipe): ImportedRecipe {
    val result =
        when (recipe.source) {
            RecipeSource.THECOCKTAILDB -> {
                val catalog = FakeCocktailCatalog().apply { detailResult = DomainResult.Success(recipe) }
                GetExternalRecipeUseCase(catalog)(requireNotNull(recipe.sourceRecipeId))
            }
            RecipeSource.GEMINI -> {
                val generation = GenerateRecipeUseCase(FakeGeneration { DomainResult.Success(recipe) })
                generation(recipe.ingredients.map { requireNotNull(it.catalogId) })
            }
            RecipeSource.MANUAL -> error("Ожидается исходный рецепт для импорта")
        }
    return assertIs<DomainResult.Success<ImportedRecipe>>(result).data
}
