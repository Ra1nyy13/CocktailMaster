package io.github.ra1nyy13.cocktailmaster.data.remote

import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkExecutor
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityObserver
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityStatus
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import retrofit2.Response
import java.net.UnknownHostException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

internal class NetworkExecutorTest {
    @Test
    fun onlyConfirmedOfflinePreventsRequestAndRecoveryNeedsAnExplicitCall() =
        runTest {
            val status = MutableStateFlow(ConnectivityStatus.UNAVAILABLE)
            val connectivity =
                object : ConnectivityObserver {
                    override fun observeConnectivity() = status
                }
            val executor = NetworkExecutor(connectivity = connectivity)
            var requests = 0

            suspend fun load() =
                executor.execute(
                    request = {
                        requests++
                        throw UnknownHostException()
                    },
                    map = { value: String -> value },
                )

            assertEquals(DomainResult.Failure(DomainError.NetworkUnavailable), load())
            status.value = ConnectivityStatus.AVAILABLE
            assertEquals(0, requests)
            assertEquals(DomainResult.Failure(DomainError.DnsFailure), load())
            status.value = ConnectivityStatus.UNKNOWN
            assertEquals(DomainResult.Failure(DomainError.DnsFailure), load())
            assertEquals(2, requests)
        }

    @Test
    fun delayedConnectivityCallbackDoesNotBlockTheRequest() =
        runTest {
            val connectivity =
                object : ConnectivityObserver {
                    override fun observeConnectivity() = flow<ConnectivityStatus> { kotlinx.coroutines.awaitCancellation() }
                }
            val executor = NetworkExecutor(connectivity = connectivity)
            assertEquals(DomainResult.Success("catalog"), executor.execute(request = { Response.success("catalog") }) { it })
            assertEquals(250L, testScheduler.currentTime)
        }

    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun closesErrorBodyEvenIfCallWasCancelled(cancelled: Boolean) =
        runTest {
            var closed = false
            val source =
                object : ForwardingSource(Buffer().writeUtf8("{}")) {
                    override fun close() {
                        closed = true
                        super.close()
                    }
                }.buffer()
            val body =
                object : ResponseBody() {
                    override fun contentType() = null

                    override fun contentLength() = 2L

                    override fun source() = source
                }
            val call =
                async {
                    NetworkExecutor().execute(
                        request = {
                            if (cancelled) currentCoroutineContext().cancel()
                            Response.error<String>(422, body)
                        },
                        map = { it },
                    )
                }
            if (cancelled) {
                assertFailsWith<CancellationException> { call.await() }
            } else {
                assertEquals(DomainResult.Failure(DomainError.Unexpected), call.await())
            }
            assertTrue(closed)
        }
}
