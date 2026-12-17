package io.github.ra1nyy13.cocktailmaster.data.integration

import io.github.ra1nyy13.cocktailmaster.data.fixture.LocalHttp
import io.github.ra1nyy13.cocktailmaster.data.fixture.details
import io.github.ra1nyy13.cocktailmaster.data.fixture.drinks
import io.github.ra1nyy13.cocktailmaster.data.fixture.preview
import io.github.ra1nyy13.cocktailmaster.data.remote.cocktaildb.api.CocktailDbApi
import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientFactory
import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientRole
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkExecutor
import io.github.ra1nyy13.cocktailmaster.data.repository.CocktailCatalogRepositoryImpl
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.AlcoholFilter
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CocktailPreview
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.domain.usecase.catalog.GetExternalRecipeUseCase
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class CocktailDbTest {
    @Test
    fun encodesSearchQueriesAndKeepsHeadersIsolated() =
        runTest {
            LocalHttp().use { http ->
                val query = "lime & mint+1"
                val repo = repository(http)
                http.enqueue(drinks(preview()))
                http.enqueue(drinks(preview()))
                assertIs<DomainResult.Success<List<CocktailPreview>>>(repo.searchByName(query))
                assertIs<DomainResult.Success<List<CocktailPreview>>>(repo.searchByIngredient(query))
                val search = http.request()
                val filter = http.request()
                assertEquals("/api/v1/search.php", search.requestUrl?.encodedPath)
                assertEquals(query, search.requestUrl?.queryParameter("s"))
                assertTrue(search.path.orEmpty().contains("%26"))
                assertEquals("/api/v1/filter.php", filter.requestUrl?.encodedPath)
                assertEquals(query, filter.requestUrl?.queryParameter("i"))
                for (request in listOf(search, filter)) {
                    assertNull(request.getHeader("X-Installation-ID"))
                    assertNull(request.getHeader("Authorization"))
                }
            }
        }

    @ParameterizedTest
    @ValueSource(strings = ["""{"drinks":null}""", """{"drinks":[]}"""])
    fun differentiatesEmptySearchAndMissingRecipe(body: String) =
        runTest {
            LocalHttp().use { http ->
                val repo = repository(http)
                repeat(2) { http.enqueue(body) }
                assertEquals(DomainResult.Success(emptyList()), repo.searchByName("Mojito"))
                assertEquals(DomainResult.Success(null), repo.getDetails("11000"))
            }
        }

    @ParameterizedTest
    @ValueSource(strings = ["{}", "<html>", """{"drinks":"None Found"}""", """{"drinks":[{"strDrink":"Mojito"}]}"""])
    fun rejectsInvalidResponseInsteadOfEmptyList(body: String) =
        runTest {
            LocalHttp().use { http ->
                http.enqueue(body)
                assertEquals(DomainResult.Failure(DomainError.InvalidResponse), repository(http).searchByName("Mojito"))
            }
        }

    @Test
    fun keepsCocktailDb422SeparateFromBackendSelectionErrors() =
        runTest {
            LocalHttp().use { http ->
                http.enqueue("{}", 422)
                http.enqueue("""{"error":{"code":"INVALID_INGREDIENT_SELECTION","message":"Invalid selection","details":[]}}""", 422)
                val repo = repository(http)
                assertEquals(DomainResult.Failure(DomainError.Unexpected), repo.searchByName("Mojito"))
                assertEquals(DomainResult.Failure(DomainError.Unexpected), repo.getDetails("11000"))
            }
        }

    @Test
    fun looksUpValidOriginalThroughDomainUseCase() =
        runTest {
            LocalHttp().use { http ->
                http.enqueue(drinks(details()))
                val result = GetExternalRecipeUseCase(repository(http))("11000")
                val recipe = assertIs<DomainResult.Success<ImportedRecipe>>(result).data.recipe
                assertEquals("11000", recipe.sourceRecipeId)
                val request = http.request()
                assertEquals("/api/v1/lookup.php?i=11000", request.path)
                assertNull(request.getHeader("X-Installation-ID"))
            }
        }

    @Test
    fun filteredDetailsRequireExplicitAlcoholClassificationWithoutExtraRequests() =
        runTest {
            LocalHttp().use { http ->
                val useCase = GetExternalRecipeUseCase(repository(http))
                val filter = AlcoholFilter.NON_ALCOHOLIC
                for (value in listOf(null, "Alcoholic", "Optional alcohol", "", "Unknown")) {
                    val body = drinks(details().let { if (value == null) it else it.replaceFirst("{", """{"strAlcoholic":"$value",""") })
                    http.enqueue(body)
                    assertEquals(DomainResult.Failure(DomainError.NotFound), useCase("11000", filter))
                    assertEquals("/api/v1/lookup.php?i=11000", http.request().path)
                    http.enqueue(body)
                    assertIs<DomainResult.Success<ImportedRecipe>>(useCase("11000"))
                    assertEquals("/api/v1/lookup.php?i=11000", http.request().path)
                }
                http.enqueue(drinks(details().replaceFirst("{", """{"strAlcoholic":"Non alcoholic",""")))
                assertIs<DomainResult.Success<ImportedRecipe>>(useCase("11000", filter))
                assertEquals("/api/v1/lookup.php?i=11000", http.request().path)
                assertEquals(11, http.server.requestCount)
            }
        }

    @Test
    fun rejectsOtherIdAndContradictoryLookup() =
        runTest {
            LocalHttp().use { http ->
                http.enqueue(drinks(details(id = "11001")))
                http.enqueue(drinks(details(), details()))
                val repo = repository(http)
                repeat(2) { assertEquals(DomainResult.Failure(DomainError.InvalidResponse), repo.getDetails("11000")) }
            }
        }

    @Test
    fun featuredDeduplicatesByFirstOccurrenceAndLimitsWithoutLookups() =
        runTest {
            LocalHttp().use { http ->
                val items = listOf(preview(title = "First"), preview(title = "Duplicate")) + (1..15).map { preview(id = "d$it") }
                http.enqueue(drinks(*items.toTypedArray()))
                val result = assertIs<DomainResult.Success<List<CocktailPreview>>>(repository(http).getFeatured()).data
                assertEquals(listOf("11000") + (1..11).map { "d$it" }, result.map { it.id })
                assertEquals("First", result.first().name)
                assertEquals("/api/v1/filter.php?c=Cocktail", http.request().path)
                assertEquals(1, http.server.requestCount)
            }
        }

    @Test
    fun ingredientSearchDecodesEveryCocktailWithoutFeaturedLimit() =
        runTest {
            LocalHttp().use { http ->
                val ids = (1..100).map { "cocktail-$it" }
                val all = ids.map { preview(id = it) }
                http.enqueue(drinks(*(all + all.first()).toTypedArray()))
                val result = assertIs<DomainResult.Success<List<CocktailPreview>>>(repository(http).searchByIngredient("Vodka"))
                assertEquals(ids + ids.first(), result.data.map { it.id })
                assertEquals("Vodka", http.request().requestUrl?.queryParameter("i"))
                assertEquals(1, http.server.requestCount)
            }
        }

    private fun repository(http: LocalHttp): CocktailCatalogRepositoryImpl =
        CocktailCatalogRepositoryImpl(
            http.api(CocktailDbApi::class.java, HttpClientFactory().create(HttpClientRole.COCKTAIL_DB)),
            NetworkExecutor(),
        )
}
