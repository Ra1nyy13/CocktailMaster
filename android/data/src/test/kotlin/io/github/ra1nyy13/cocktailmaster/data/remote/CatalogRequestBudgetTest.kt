package io.github.ra1nyy13.cocktailmaster.data.remote

import io.github.ra1nyy13.cocktailmaster.data.remote.network.CatalogRequestBudget
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkExecutor
import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkOperation
import io.github.ra1nyy13.cocktailmaster.data.remote.network.retryAfterSeconds
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityObserver
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityStatus
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import retrofit2.Response
import java.net.SocketTimeoutException
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
internal class CatalogRequestBudgetTest {
    @Test
    fun paginationAndRetryHaveOneBudget() =
        runTest {
            var attempts = 0
            val result =
                CatalogRequestBudget(null, testScheduler.timeSource).run {
                    request {
                        delay(88_000)
                        Response.success("first page")
                    }
                    request {
                        if (++attempts == 1) throw SocketTimeoutException()
                        delay(31_000)
                        Response.success("second page")
                    }
                    DomainResult.Success(Unit)
                }
            assertEquals(DomainResult.Failure(DomainError.Timeout), result)
            assertEquals(2, attempts)
            assertEquals(120_000L, testScheduler.currentTime)
        }

    @Test
    fun preservesServerErrorWhenRetryWaitEqualsTheBudget() =
        runTest {
            var requests = 0
            val result =
                CatalogRequestBudget(null, testScheduler.timeSource).run {
                    NetworkExecutor().execute(NetworkOperation.IngredientList, request = {
                        request {
                            requests++
                            gatewayError(503, 120)
                        }
                    }) { it }
                }
            assertEquals(DomainResult.Failure(DomainError.ServiceUnavailableWithRetry(120)), result)
            assertEquals(1, requests)
            assertEquals(0L, testScheduler.currentTime)
        }

    @ParameterizedTest
    @CsvSource("502,unavailable", "503,unavailable", "504,timeout")
    fun preservesOriginalResponseWhenEarlierPageUsedMostOfTheBudget(
        statusCode: Int,
        expected: String,
    ) = runTest {
        var requests = 0
        val result =
            CatalogRequestBudget(null, testScheduler.timeSource).run {
                request {
                    requests++
                    delay(112_000)
                    Response.success("first page")
                }
                NetworkExecutor().execute(NetworkOperation.IngredientList, request = {
                    request {
                        requests++
                        gatewayError(statusCode, 12)
                    }
                }) { it }
            }
        val error = if (expected == "timeout") DomainError.TimeoutWithRetry(12) else DomainError.ServiceUnavailableWithRetry(12)
        assertEquals(DomainResult.Failure(error), result)
        assertEquals(2, requests)
        assertEquals(112_000L, testScheduler.currentTime)
    }

    @Test
    fun cancelsWaitingRetryWithoutStartingIt() =
        runTest {
            var attempts = 0
            val load =
                async {
                    CatalogRequestBudget(null, testScheduler.timeSource).run {
                        request<String> {
                            attempts++
                            throw SocketTimeoutException()
                        }
                        DomainResult.Success(Unit)
                    }
                }
            runCurrent()
            load.cancelAndJoin()
            assertEquals(1, attempts)
            assertEquals(true, load.isCancelled)
        }

    @Test
    fun expiredRetryAfterIsNotRestartedWhenConnectionDropsDuringBackoff() =
        runTest {
            val status = MutableStateFlow(ConnectivityStatus.AVAILABLE)
            val connectivity =
                object : ConnectivityObserver {
                    override fun observeConnectivity() = status
                }
            var requests = 0
            val load =
                async {
                    CatalogRequestBudget(connectivity, testScheduler.timeSource).run {
                        NetworkExecutor().execute(NetworkOperation.IngredientList, request = {
                            request {
                                requests++
                                gatewayError(504, 10)
                            }
                        }) { it }
                    }
                }
            runCurrent()
            status.value = ConnectivityStatus.UNAVAILABLE
            assertEquals(DomainResult.Failure(DomainError.Timeout), load.await())
            assertEquals(10_000L, testScheduler.currentTime)
            assertEquals(1, requests)
        }

    @Test
    fun doesNotRetryAfterConnectionIsLostDuringDelay() =
        runTest {
            val status = MutableStateFlow(ConnectivityStatus.AVAILABLE)
            val connectivity =
                object : ConnectivityObserver {
                    override fun observeConnectivity() = status
                }
            var attempts = 0
            val load =
                async {
                    CatalogRequestBudget(connectivity, testScheduler.timeSource).run {
                        try {
                            request<String> {
                                attempts++
                                throw SocketTimeoutException()
                            }
                            DomainResult.Success(Unit)
                        } catch (_: SocketTimeoutException) {
                            DomainResult.Failure(DomainError.Timeout)
                        }
                    }
                }
            runCurrent()
            status.value = ConnectivityStatus.UNAVAILABLE
            assertEquals(DomainResult.Failure(DomainError.Timeout), load.await())
            assertEquals(1, attempts)
        }

    @Test
    fun understandsHttpDateAndRejectsElapsedDate() {
        val now = Instant.parse("2026-12-16T12:00:00Z")
        assertEquals(9, retryAfterSeconds("Wed, 16 Dec 2026 12:00:09 GMT", now))
        assertEquals(null, retryAfterSeconds("Wed, 16 Dec 2026 12:00:00 GMT", now))
    }

    private fun gatewayError(
        status: Int,
        retryAfter: Int,
    ): Response<String> =
        Response.error(
            "{}".toResponseBody(),
            okhttp3.Response
                .Builder()
                .request(Request.Builder().url("https://example.com/ingredients").build())
                .protocol(Protocol.HTTP_1_1)
                .code(status)
                .message("Gateway error")
                .header("Retry-After", retryAfter.toString())
                .build(),
        )
}
