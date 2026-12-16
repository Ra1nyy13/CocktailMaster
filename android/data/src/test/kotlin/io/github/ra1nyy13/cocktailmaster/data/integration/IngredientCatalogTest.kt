package io.github.ra1nyy13.cocktailmaster.data.integration

import io.github.ra1nyy13.cocktailmaster.data.fixture.LocalHttp
import io.github.ra1nyy13.cocktailmaster.data.fixture.id
import io.github.ra1nyy13.cocktailmaster.data.fixture.ingredient
import io.github.ra1nyy13.cocktailmaster.data.fixture.page
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.api.IngredientApi
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.IngredientDto
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.dto.IngredientPageDto
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkExecutor
import io.github.ra1nyy13.cocktailmaster.data.remote.network.networkJson
import io.github.ra1nyy13.cocktailmaster.data.repository.IngredientCatalogRepositoryImpl
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.catalog.CatalogIngredient
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import retrofit2.Response
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

internal class IngredientCatalogTest {
    @Test
    fun emptyCatalogRequestsFirstPage() =
        runBlocking {
            LocalHttp().use { http ->
                http.enqueue(page(total = 0))
                assertEquals(DomainResult.Success(emptyList()), repository(http).getAll())
                assertEquals("/api/v1/ingredients?limit=100&offset=0", http.request().path)
            }
        }

    @ParameterizedTest
    @CsvSource("8,1", "100,1", "101,2")
    fun advancesByActualPageSizeAndStopsAtTotal(
        total: Int,
        requests: Int,
    ) = runBlocking {
        LocalHttp().use { http ->
            (1..total).chunked(100).forEachIndexed { index, items ->
                http.enqueue(page(index * 100L, total.toLong(), *items.map { ingredient(it) }.toTypedArray()))
            }
            val result = assertIs<DomainResult.Success<List<CatalogIngredient>>>(repository(http).getAll())
            assertEquals((1..total).map(::id), result.data.map { it.id })
            assertEquals(requests, http.server.requestCount)
        }
    }

    @Test
    fun preservesFirstDuplicateAndUsesRawItemsToAdvance() =
        runBlocking {
            LocalHttp().use { http ->
                http.enqueue(page(0, 5, ingredient(1), ingredient(2)))
                http.enqueue(page(2, 5, ingredient(2, "Изменённый", id(2).uppercase()), ingredient(3)))
                http.enqueue(page(4, 5, ingredient(4)))
                val result = assertIs<DomainResult.Success<List<CatalogIngredient>>>(repository(http).getAll())
                assertEquals((1..4).map(::id), result.data.map { it.id })
                assertEquals("Джин", result.data[1].name)
                assertEquals(listOf("0", "2", "4"), List(3) { http.request().requestUrl?.queryParameter("offset") })
            }
        }

    @Test
    fun acceptsLatestTotalIncludingEmptyPageAfterShrink() =
        runBlocking {
            LocalHttp().use { http ->
                http.enqueue(page(0, 10, ingredient()))
                http.enqueue(page(1, 0))
                assertEquals(1, assertIs<DomainResult.Success<List<CatalogIngredient>>>(repository(http).getAll()).data.size)
            }
        }

    @Test
    fun followsTotalWhenItIncreases() =
        runBlocking {
            LocalHttp().use { http ->
                http.enqueue(page(0, 2, ingredient(1)))
                http.enqueue(page(1, 3, ingredient(2)))
                http.enqueue(page(2, 3, ingredient(3)))
                val result = assertIs<DomainResult.Success<List<CatalogIngredient>>>(repository(http).getAll())
                assertEquals((1..3).map(::id), result.data.map { it.id })
            }
        }

    @ParameterizedTest
    @CsvSource("1,1,100", "0,1,99", "0,-1,100", "0,5,100")
    fun rejectsInvalidMetadataOrLackOfProgress(
        offset: Long,
        total: Long,
        limit: Int,
    ) = runBlocking {
        LocalHttp().use { http ->
            http.enqueue(page(offset, total, limit = limit))
            assertEquals(DomainResult.Failure(DomainError.InvalidResponse), repository(http).getAll())
        }
    }

    @Test
    fun returnsErrorAtSafetyBoundOrLaterHttpFailure() =
        runBlocking {
            LocalHttp().use { http ->
                http.enqueue(page(0, Long.MAX_VALUE, ingredient()))
                assertEquals(DomainResult.Failure(DomainError.InvalidResponse), repository(http, 1).getAll())
                http.enqueue(page(0, 2, ingredient()))
                repeat(2) { http.enqueue("<html>", 503) }
                assertEquals(DomainResult.Failure(DomainError.ServiceUnavailable), repository(http).getAll())
            }
        }

    @Test
    fun loadsDetailAndRejectsMismatchedId() =
        runBlocking {
            LocalHttp().use { http ->
                http.enqueue(ingredient(1))
                http.enqueue(ingredient(2))
                val repo = repository(http)
                assertEquals(id(1), assertIs<DomainResult.Success<CatalogIngredient?>>(repo.getById(id(1).uppercase())).data?.id)
                val request = http.request()
                assertEquals("/api/v1/ingredients/${id(1)}", request.path)
                assertEquals(null, request.getHeader("X-Installation-ID"))
                assertEquals(DomainResult.Failure(DomainError.InvalidResponse), repo.getById(id(1)))
            }
        }

    @Test
    fun distinguishes404FromBadJsonAndInvalidInput() =
        runBlocking {
            LocalHttp().use { http ->
                val repo = repository(http)
                http.enqueue("""{"error":{"code":"INGREDIENT_NOT_FOUND","message":"Missing ingredient","details":[]}}""", 404)
                http.enqueue("<html>")
                assertEquals(DomainResult.Success(null), repo.getById(id(1)))
                assertEquals(DomainResult.Failure(DomainError.InvalidResponse), repo.getById(id(1)))
                assertEquals(
                    DomainResult.Failure(DomainError.Validation(listOf(InputValidationError.InvalidInternalId))),
                    repo.getById("bad"),
                )
                assertEquals(2, http.server.requestCount)
            }
        }

    @Test
    fun rejects404WithoutAConfirmedMissingIngredient() =
        runBlocking {
            LocalHttp().use { http ->
                http.server.enqueue(MockResponse().setResponseCode(404).setHeader("Content-Type", "text/html").setBody("<html>404</html>"))
                http.enqueue("{", 404)
                http.enqueue("", 404)
                http.enqueue("""{"error":{"code":"INGREDIENT_NOT_FOUND","message":"Missing details"}}""", 404)
                http.enqueue("""{"error":{"code":"OTHER","message":"Unknown error","details":[]}}""", 404)

                val repo = repository(http)
                repeat(5) {
                    assertEquals(DomainResult.Failure(DomainError.InvalidResponse), repo.getById(id(1)))
                }
                assertEquals(5, http.server.requestCount)
            }
        }

    @Test
    fun rejectsErrorsForTheWrongBackendOperation() =
        runBlocking {
            LocalHttp().use { http ->
                http.enqueue("""{"error":{"code":"INGREDIENT_NOT_FOUND","message":"Missing ingredient","details":[]}}""", 404)
                val invalidSelection = """{"error":{"code":"INVALID_INGREDIENT_SELECTION","message":"Invalid selection","details":[]}}"""
                repeat(2) { http.enqueue(invalidSelection, 422) }

                val repo = repository(http)
                assertEquals(DomainResult.Failure(DomainError.InvalidResponse), repo.getAll())
                assertEquals(DomainResult.Failure(DomainError.Unexpected), repo.getAll())
                assertEquals(DomainResult.Failure(DomainError.Unexpected), repo.getById(id(1)))
            }
        }

    @Test
    fun cancellationAfterFirstPagePreventsNextCall() =
        runBlocking {
            var calls = 0
            val api =
                object : IngredientApi {
                    override suspend fun page(
                        limit: Int,
                        offset: Long,
                    ): Response<IngredientPageDto> {
                        calls++
                        val response = networkJson.decodeFromString<IngredientPageDto>(page(0, 2, ingredient()))
                        currentCoroutineContext().cancel()
                        return Response.success(response)
                    }

                    override suspend fun ingredient(id: String): Response<IngredientDto> = error("Unexpected detail call")
                }
            val catalog = IngredientCatalogRepositoryImpl(api, NetworkExecutor())
            val load = async { catalog.getAll() }
            assertFailsWith<CancellationException> { load.await() }
            assertEquals(1, calls)
        }

    @Test
    fun retries503OnlyOnceAcrossPagesIncludingZeroRetryAfter() =
        runBlocking {
            LocalHttp().use { http ->
                http.server.enqueue(MockResponse().setResponseCode(503).addHeader("Retry-After", "0"))
                http.enqueue(page(0, 2, ingredient()))
                http.enqueue("", 504)
                assertEquals(DomainResult.Failure(DomainError.Timeout), repository(http).getAll())
                assertEquals(3, http.server.requestCount)
                assertEquals(listOf("0", "0", "1"), List(3) { http.request().requestUrl?.queryParameter("offset") })
            }
        }

    @ParameterizedTest
    @CsvSource("502,2", "503,2", "504,2")
    fun retriesGatewayErrorsRespectingRetryAfter(
        status: Int,
        seconds: Long,
    ) = runBlocking {
        LocalHttp().use { http ->
            http.server.enqueue(MockResponse().setResponseCode(status).addHeader("Retry-After", seconds))
            http.enqueue(page(total = 0))
            assertEquals(DomainResult.Success(emptyList()), repository(http).getAll())
            assertEquals(2, http.server.requestCount)
        }
    }

    @ParameterizedTest
    @CsvSource("502,unavailable", "503,unavailable", "504,timeout")
    fun gatewayRetryAfterBeyondBudgetReturnsWithoutAnotherHttpCall(
        status: Int,
        expected: String,
    ) = runBlocking {
        LocalHttp().use { http ->
            http.server.enqueue(MockResponse().setResponseCode(status).addHeader("Retry-After", "180"))
            http.enqueue(page(total = 0))
            val error = if (expected == "timeout") DomainError.TimeoutWithRetry(180) else DomainError.ServiceUnavailableWithRetry(180)
            assertEquals(DomainResult.Failure(error), withTimeout(5_000) { repository(http).getAll() })
            assertEquals(1, http.server.requestCount)
        }
    }

    @ParameterizedTest
    @CsvSource("400", "404", "408", "422", "429", "500")
    fun doesNotRetryOtherHttpFailures(status: Int) =
        runBlocking {
            LocalHttp().use { http ->
                http.enqueue("", status)
                assertIs<DomainResult.Failure>(repository(http).getAll())
                assertEquals(1, http.server.requestCount)
            }
        }

    private fun repository(
        http: LocalHttp,
        maxPages: Int = 100,
    ) = IngredientCatalogRepositoryImpl(http.api(IngredientApi::class.java), NetworkExecutor(), maxPages)
}
