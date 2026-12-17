package io.github.ra1nyy13.cocktailmaster.data.repository

import io.github.ra1nyy13.cocktailmaster.data.mapper.CocktailDbMapper
import io.github.ra1nyy13.cocktailmaster.data.mapper.toAlcoholType
import io.github.ra1nyy13.cocktailmaster.data.mapper.toDomain
import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.api.CocktailDbApi
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkExecutor
import io.github.ra1nyy13.cocktailmaster.data.remote.network.expectPayload
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholFilter
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholType
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.repository.CocktailCatalogRepository

internal class CocktailCatalogRepositoryImpl(
    private val api: CocktailDbApi,
    private val network: NetworkExecutor,
    private val mapper: CocktailDbMapper = CocktailDbMapper(),
) : CocktailCatalogRepository {
    override suspend fun searchByName(query: String): DomainResult<List<CocktailPreview>> =
        network.execute(request = { api.searchByName(query) }) { body -> body.drinks.orEmpty().map { it.toDomain() } }

    override suspend fun searchByIngredient(ingredient: String): DomainResult<List<CocktailPreview>> =
        network.execute(request = { api.searchByIngredient(ingredient) }) { body -> body.drinks.orEmpty().map { it.toDomain() } }

    override suspend fun getDetails(
        sourceRecipeId: String,
        filter: AlcoholFilter,
    ): DomainResult<CocktailRecipe?> =
        network.execute(request = { api.details(sourceRecipeId) }) { body ->
            val recipes = body.drinks.orEmpty()
            expectPayload(recipes.size <= 1)
            recipes.singleOrNull()?.let { dto ->
                expectPayload(dto.id == sourceRecipeId)
                val required = filter.requiredAlcohol()
                if (required == null || dto.alcohol.toAlcoholType() == required) mapper.details(dto) else null
            }
        }

    override suspend fun getFeatured(filter: AlcoholFilter): DomainResult<List<CocktailPreview>> {
        val inferred = filter.requiredAlcohol()
        return network.execute(request = {
            when (filter) {
                AlcoholFilter.ALL -> api.byCategory("Cocktail")
                AlcoholFilter.ALCOHOLIC -> api.byAlcohol("Alcoholic")
                AlcoholFilter.NON_ALCOHOLIC -> api.byAlcohol("Non_Alcoholic")
            }
        }) { body ->
            body.drinks
                .orEmpty()
                .map { it.toDomain(inferred) }
                .distinctBy { it.id }
                .take(12)
        }
    }
}

private fun AlcoholFilter.requiredAlcohol(): AlcoholType? =
    when (this) {
        AlcoholFilter.ALL -> null
        AlcoholFilter.ALCOHOLIC -> AlcoholType.ALCOHOLIC
        AlcoholFilter.NON_ALCOHOLIC -> AlcoholType.NON_ALCOHOLIC
    }
