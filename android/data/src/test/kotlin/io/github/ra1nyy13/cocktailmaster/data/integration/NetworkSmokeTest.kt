package io.github.ra1nyy13.cocktailmaster.data.integration

import io.github.ra1nyy13.cocktailmaster.data.remote.backend.api.IngredientApi
import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.api.CocktailDbApi
import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientFactory
import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientRole
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkConfig
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkExecutor
import io.github.ra1nyy13.cocktailmaster.data.remote.network.retrofit
import io.github.ra1nyy13.cocktailmaster.data.repository.CocktailCatalogRepositoryImpl
import io.github.ra1nyy13.cocktailmaster.data.repository.IngredientCatalogRepositoryImpl
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetExternalRecipeUseCase
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Tag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Tag("network-smoke")
internal class NetworkSmokeTest {
    @Test
    fun readsAndMapsRealCatalogs() =
        runBlocking {
            val config = NetworkConfig()
            val factory = HttpClientFactory()
            val backend = factory.create(HttpClientRole.CATALOG)
            val external = factory.create(HttpClientRole.COCKTAIL_DB)
            val executor = NetworkExecutor()
            try {
                val ingredients =
                    IngredientCatalogRepositoryImpl(
                        retrofit(config.backendUrl, backend).create(IngredientApi::class.java),
                        executor,
                    )
                val cocktails =
                    CocktailCatalogRepositoryImpl(
                        retrofit(config.cocktailDbUrl, external).create(CocktailDbApi::class.java),
                        executor,
                    )
                val items = assertIs<DomainResult.Success<List<CatalogIngredient>>>(ingredients.getAll()).data
                assertTrue(items.isNotEmpty())
                val first = items.first()
                assertNotNull(InternalId.canonical(first.id))
                assertTrue(first.category.code.isNotBlank())

                val search = cocktails.searchByName("Mojito")
                val previews =
                    when (search) {
                        is DomainResult.Success -> search.data
                        is DomainResult.Failure -> error("TheCocktailDB search: ${search.error}")
                    }
                val preview = assertNotNull(previews.firstOrNull { it.name.equals("Mojito", ignoreCase = true) })
                val detail = GetExternalRecipeUseCase(cocktails)(preview.id)
                val imported = assertIs<DomainResult.Success<ImportedRecipe>>(detail).data.recipe
                assertEquals(RecipeSource.THECOCKTAILDB, imported.source)
                assertEquals(preview.id, imported.sourceRecipeId)
                val featured = assertIs<DomainResult.Success<List<CocktailPreview>>>(cocktails.getFeatured()).data
                assertTrue(featured.size in 1..12)
                println("Backend ingredients: ${items.size}; TheCocktailDB search: ${previews.size}; featured: ${featured.size}")
            } finally {
                listOf(backend, external).forEach {
                    it.dispatcher.cancelAll()
                    it.connectionPool.evictAll()
                    it.dispatcher.executorService.shutdown()
                }
            }
        }
}
