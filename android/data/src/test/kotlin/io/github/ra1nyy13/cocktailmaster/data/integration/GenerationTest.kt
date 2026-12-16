package io.github.ra1nyy13.cocktailmaster.data.integration

import io.github.ra1nyy13.cocktailmaster.data.fixture.LocalHttp
import io.github.ra1nyy13.cocktailmaster.data.fixture.generatedJson
import io.github.ra1nyy13.cocktailmaster.data.fixture.id
import io.github.ra1nyy13.cocktailmaster.data.fixture.selectedIds
import io.github.ra1nyy13.cocktailmaster.data.remote.backend.api.GenerationApi
import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientFactory
import io.github.ra1nyy13.cocktailmaster.data.remote.network.HttpClientRole
import io.github.ra1nyy13.cocktailmaster.data.remote.network.InstallationIdInterceptor
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkExecutor
import io.github.ra1nyy13.cocktailmaster.data.remote.network.networkJson
import io.github.ra1nyy13.cocktailmaster.data.repository.RecipeGenerationRepositoryImpl
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.ImportedRecipe
import io.github.ra1nyy13.cocktailmaster.domain.usecase.constructor.GenerateRecipeUseCase
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.SocketPolicy
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class GenerationTest {
    @Test
    fun actualJsonBecomesImportedRecipeThroughUseCase() =
        runTest {
            LocalHttp().use { http ->
                http.enqueue(generatedJson())
                val generated = GenerateRecipeUseCase(repository(http))(selectedIds)
                assertEquals(id(50), assertIs<DomainResult.Success<ImportedRecipe>>(generated).data.recipe.id)
                val call = http.request()
                assertEquals("/api/v1/generate", call.path)
                assertEquals("POST", call.method)
                assertEquals(listOf(id(100)), call.headers.values("X-Installation-ID"))
                assertTrue(call.getHeader("Content-Type").orEmpty().startsWith("application/json"))
                val expected = """{"ingredientIds":["${id(1)}","${id(2)}"]}"""
                assertEquals(networkJson.parseToJsonElement(expected), networkJson.parseToJsonElement(call.body.readUtf8()))
            }
        }

    @ParameterizedTest
    @ValueSource(ints = [307, 308, 401, 407, 408, 421, 429, 503])
    fun neverResendsOnFollowUpStatuses(status: Int) =
        runTest {
            LocalHttp().use { http ->
                val retryAfter = if (status == 429) "30" else "0"
                http.server.enqueue(
                    MockResponse()
                        .setResponseCode(status)
                        .addHeader("Location", "/different")
                        .addHeader("Retry-After", retryAfter),
                )
                http.enqueue(generatedJson())
                val error =
                    when (status) {
                        407 -> DomainError.TransportFailure
                        408 -> DomainError.Timeout
                        429 -> DomainError.RateLimited(30)
                        503 -> DomainError.ServiceUnavailable
                        else -> DomainError.Unexpected
                    }
                assertEquals(DomainResult.Failure(error), repository(http).generate(selectedIds))
                assertEquals(1, http.server.requestCount)
            }
        }

    @Test
    fun doesNotResendAfterConnectionDropsAfterPost() =
        runTest {
            LocalHttp().use { http ->
                http.server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
                http.enqueue(generatedJson())
                assertIs<DomainResult.Failure>(repository(http).generate(selectedIds))
                assertEquals(1, http.server.requestCount)
            }
        }

    @Test
    fun mapsStructuredErrorsAndKeepsServerMessagesOutOfDomain() =
        runTest {
            LocalHttp().use { http ->
                fun failure(
                    code: String,
                    field: String? = null,
                ): String {
                    val detail = if (field == null) "" else """{"reason":"UNKNOWN_INGREDIENT","field":"$field","message":"internal"}"""
                    return """{"error":{"code":"$code","message":"internal","details":[$detail]}}"""
                }
                http.enqueue(failure("INVALID_REQUEST"), 400)
                http.enqueue(failure("INVALID_INGREDIENT_SELECTION", "ingredientIds[1]"), 422)
                http.enqueue(failure("INVALID_INGREDIENT_SELECTION", "ingredientIds[999]"), 422)
                http.enqueue(failure("INVALID_GENERATION_RESULT"), 502)
                http.server.enqueue(MockResponse().setResponseCode(503).addHeader("Retry-After", "5"))
                http.enqueue("{}", 504)
                val expected =
                    listOf(
                        DomainError.Validation(listOf(InputValidationError.InvalidServerRequest)),
                        DomainError.Validation(listOf(InputValidationError.UnknownSelectedIngredient(1, id(2)))),
                        DomainError.Validation(listOf(InputValidationError.InvalidIngredientSelection)),
                        DomainError.InvalidResponse,
                        DomainError.ServiceUnavailableWithRetry(5),
                        DomainError.Timeout,
                    )
                val repo = repository(http)
                for (error in expected) assertEquals(DomainResult.Failure(error), repo.generate(selectedIds))
                assertEquals(expected.size, http.server.requestCount)
            }
        }

    @Test
    fun rejectsMalformedAndEmptySuccess() =
        runTest {
            LocalHttp().use { http ->
                http.enqueue("<html>")
                http.enqueue("")
                http.enqueue("", 204)
                val repo = repository(http)
                repeat(3) { assertEquals(DomainResult.Failure(DomainError.InvalidResponse), repo.generate(selectedIds)) }
            }
        }

    @Test
    fun treatsUnrecognized422AsUnexpected() =
        runTest {
            LocalHttp().use { http ->
                http.enqueue("""{"error":{"code":"OTHER","message":"Unknown error","details":[]}}""", 422)
                http.enqueue("{}", 422)
                val repo = repository(http)
                repeat(2) {
                    assertEquals(DomainResult.Failure(DomainError.Unexpected), repo.generate(selectedIds))
                }
            }
        }

    @Test
    fun timesOutSingleCall() =
        runTest {
            LocalHttp().use { http ->
                http.server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
                assertEquals(DomainResult.Failure(DomainError.Timeout), repository(http, 500).generate(selectedIds))
                assertEquals(1, http.server.requestCount)
            }
        }

    @Test
    fun propagatesCancellationAndSendsNoAdditionalPost() =
        runTest {
            LocalHttp().use { http ->
                http.server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
                val call = async { repository(http).generate(selectedIds) }
                withContext(Dispatchers.IO) { assertEquals("POST", http.request().method) }
                call.cancel()
                assertFailsWith<CancellationException> { call.await() }
                assertEquals(1, http.server.requestCount)
            }
        }

    private fun repository(
        http: LocalHttp,
        timeoutMillis: Long = 5000,
    ): RecipeGenerationRepositoryImpl {
        val installation = InstallationIdInterceptor(checkNotNull(http.baseUrl.resolve("generate"))) { id(100) }
        val client =
            HttpClientFactory()
                .create(HttpClientRole.GENERATION, installation)
                .newBuilder()
                .callTimeout(timeoutMillis, TimeUnit.MILLISECONDS)
                .build()
        return RecipeGenerationRepositoryImpl(http.api(GenerationApi::class.java, client), NetworkExecutor())
    }
}
