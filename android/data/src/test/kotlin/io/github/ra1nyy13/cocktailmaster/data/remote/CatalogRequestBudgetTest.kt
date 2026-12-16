package io.github.ra1nyy13.cocktailmaster.data.remote

import io.github.ra1nyy13.cocktailmaster.data.remote.network.CatalogRequestBudget
import io.github.ra1nyy13.cocktailmaster.data.remote.network.retryAfterSeconds
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityObserver
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityStatus
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import retrofit2.Response
import java.net.SocketTimeoutException
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

internal class CatalogRequestBudgetTest {
    @Test
    fun paginationAndRetryHaveOneBudget() =
        runTest {
            var attempts = 0
            val result =
                CatalogRequestBudget(null).run {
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
    fun cancelsWaitingRetryWithoutStartingIt() =
        runTest {
            var attempts = 0
            val load =
                async {
                    CatalogRequestBudget(null).run {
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
                    CatalogRequestBudget(connectivity).run {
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
}
