package io.github.ra1nyy13.cocktailmaster.data.device

import app.cash.turbine.test
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityStatus
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class ConnectivityTest {
    @Test
    fun requiresInternetAndValidation() {
        assertEquals(ConnectivityStatus.AVAILABLE, connectivityStatus(true, true))
        assertEquals(ConnectivityStatus.UNAVAILABLE, connectivityStatus(true, false))
        assertEquals(ConnectivityStatus.UNAVAILABLE, connectivityStatus(false, true))
        assertEquals(ConnectivityStatus.UNAVAILABLE, connectivityStatus(false, false))
    }

    @Test
    fun observesCurrentStatusAndReleasesCallbackOnCancellation() =
        runTest {
            val source = FakeConnectivity()
            ConnectivityObserverImpl(source).observeConnectivity().test {
                assertEquals(ConnectivityStatus.UNKNOWN, awaitItem())
                source.change(ConnectivityStatus.AVAILABLE)
                assertEquals(ConnectivityStatus.AVAILABLE, awaitItem())
                source.change(ConnectivityStatus.AVAILABLE)
                source.change(ConnectivityStatus.UNAVAILABLE)
                assertEquals(ConnectivityStatus.UNAVAILABLE, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            assertNull(source.listener)
        }

    @Test
    fun representsMissingPermissionAsUnknown() =
        runTest {
            val source =
                object : ConnectivitySource {
                    override fun current(): ConnectivityStatus = error("unexpected")

                    override fun register(onChange: () -> Unit): () -> Unit = throw SecurityException()
                }
            ConnectivityObserverImpl(source).observeConnectivity().test {
                assertEquals(ConnectivityStatus.UNKNOWN, awaitItem())
                awaitComplete()
            }
        }
}

private class FakeConnectivity : ConnectivitySource {
    var listener: (() -> Unit)? = null
    private var status = ConnectivityStatus.UNKNOWN

    override fun current() = status

    override fun register(onChange: () -> Unit): () -> Unit {
        listener = onChange
        return { listener = null }
    }

    fun change(value: ConnectivityStatus) {
        status = value
        listener?.invoke()
    }
}
