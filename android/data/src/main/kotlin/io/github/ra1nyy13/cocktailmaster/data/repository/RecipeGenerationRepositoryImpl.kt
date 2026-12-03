package io.github.ra1nyy13.cocktailmaster.data.repository

import io.github.ra1nyy13.cocktailmaster.data.mapper.toDomain
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.api.GenerationApi
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.GenerateRequestDto
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkExecutor
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkOperation
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.repository.RecipeGenerationRepository

internal class RecipeGenerationRepositoryImpl(
    private val api: GenerationApi,
    private val network: NetworkExecutor,
) : RecipeGenerationRepository {
    override suspend fun generate(ingredientIds: List<String>): DomainResult<CocktailRecipe> {
        val snapshot = ingredientIds.toList()
        return network.execute(NetworkOperation.Generation(snapshot), request = { api.generate(GenerateRequestDto(snapshot)) }) { dto ->
            dto.toDomain()
        }
    }
}
