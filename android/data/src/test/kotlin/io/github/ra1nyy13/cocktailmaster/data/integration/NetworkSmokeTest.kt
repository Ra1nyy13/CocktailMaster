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
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetExternalRecipeUseCase
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Tag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Tag("network-smoke")
internal class NetworkSmokeTest {
    private val config = NetworkConfig()
    private val network = NetworkExecutor()

    @Test
    fun readsBackendCatalog() =
        runBlocking {
            withClient(HttpClientRole.CATALOG) { client ->
                val api = retrofit(config.backendUrl, client).create(IngredientApi::class.java)
                val items = requireSuccess("Backend catalog", IngredientCatalogRepositoryImpl(api, network).getAll())
                assertTrue(items.isNotEmpty())
                assertTrue(items.all { InternalId.canonical(it.id) != null && it.category.code.isNotBlank() })
                println("Backend ingredients: ${items.size}")
            }
        }

    @Test
    fun readsExternalSearchLookupAndFeatured() =
        runBlocking {
            withClient(HttpClientRole.COCKTAIL_DB) { client ->
                val api = retrofit(config.cocktailDbUrl, client).create(CocktailDbApi::class.java)
                val cocktails = CocktailCatalogRepositoryImpl(api, network)
                val previews = requireSuccess("TheCocktailDB search", cocktails.searchByName("Mojito"))
                val preview = assertNotNull(previews.firstOrNull { it.name.equals("Mojito", ignoreCase = true) })
                val imported = requireSuccess("TheCocktailDB lookup", GetExternalRecipeUseCase(cocktails)(preview.id)).recipe
                assertEquals(RecipeSource.THECOCKTAILDB, imported.source)
                assertEquals(preview.id, imported.sourceRecipeId)
                val featured = requireSuccess("TheCocktailDB featured", cocktails.getFeatured())
                assertTrue(featured.size in 1..12)
                println("TheCocktailDB search: ${previews.size}; featured: ${featured.size}")
            }
        }

    private inline fun withClient(
        role: HttpClientRole,
        block: (OkHttpClient) -> Unit,
    ) {
        val client = HttpClientFactory(::println).create(role)
        try {
            block(client)
        } finally {
            client.dispatcher.cancelAll()
            client.connectionPool.evictAll()
            client.dispatcher.executorService.shutdown()
        }
    }

    private fun <T> requireSuccess(
        operation: String,
        result: DomainResult<T>,
    ): T =
        when (result) {
            is DomainResult.Success -> result.data
            is DomainResult.Failure -> error("$operation: ${result.error}")
        }
}
