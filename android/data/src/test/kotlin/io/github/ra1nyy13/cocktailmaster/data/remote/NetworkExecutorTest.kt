package io.github.ra1nyy13.cocktailmaster.data.remote

import io.github.ra1nyy13.cocktailmaster.data.remote.network.NetworkExecutor
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import retrofit2.Response
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

internal class NetworkExecutorTest {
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
