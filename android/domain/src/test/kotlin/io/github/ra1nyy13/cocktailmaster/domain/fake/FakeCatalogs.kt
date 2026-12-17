package io.github.ra1nyy13.cocktailmaster.domain.fake

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholFilter
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.repository.CocktailCatalogRepository
import io.github.ra1nyy13.cocktailmaster.domain.repository.IngredientCatalogRepository
import io.github.ra1nyy13.cocktailmaster.domain.repository.RecipeGenerationRepository

internal class FakeIngredientCatalog : IngredientCatalogRepository {
    var response: DomainResult<List<CatalogIngredient>> = DomainResult.Success(emptyList())

    override suspend fun getAll() = response

    override suspend fun getById(id: String): DomainResult<CatalogIngredient?> =
        when (val result = response) {
            is DomainResult.Failure -> result
            is DomainResult.Success -> DomainResult.Success(result.data.firstOrNull { it.id == id })
        }
}

internal class FakeCocktailCatalog : CocktailCatalogRepository {
    val requests = mutableListOf<Pair<String, String>>()
    var searchResult: DomainResult<List<CocktailPreview>> = DomainResult.Success(emptyList())
    var featuredResult: DomainResult<List<CocktailPreview>> = DomainResult.Success(emptyList())
    var detailResult: DomainResult<CocktailRecipe?> = DomainResult.Success(null)

    override suspend fun searchByName(query: String): DomainResult<List<CocktailPreview>> {
        requests += "name" to query
        return searchResult
    }

    override suspend fun searchByIngredient(ingredient: String): DomainResult<List<CocktailPreview>> {
        requests += "ingredient" to ingredient
        return searchResult
    }

    override suspend fun getDetails(
        sourceRecipeId: String,
        filter: AlcoholFilter,
    ): DomainResult<CocktailRecipe?> {
        requests += "details" to sourceRecipeId
        return detailResult
    }

    var lastFeaturedFilter: AlcoholFilter? = null

    override suspend fun getFeatured(filter: AlcoholFilter): DomainResult<List<CocktailPreview>> {
        lastFeaturedFilter = filter
        return featuredResult
    }
}

internal class FakeGeneration(
    var produce: suspend () -> DomainResult<CocktailRecipe>,
) : RecipeGenerationRepository {
    val requests = mutableListOf<List<String>>()

    override suspend fun generate(ingredientIds: List<String>): DomainResult<CocktailRecipe> {
        requests += ingredientIds.toList()
        return produce()
    }
}
