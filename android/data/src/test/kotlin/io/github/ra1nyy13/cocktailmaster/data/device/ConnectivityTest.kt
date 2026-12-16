package io.github.ra1nyy13.cocktailmaster.data.device

import app.cash.turbine.test
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityStatus
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class ConnectivityTest {
    @Test
    fun distinguishesUnvalidatedInternetFromConfirmedOffline() {
        assertEquals(ConnectivityStatus.AVAILABLE, connectivityStatus(true, true))
        assertEquals(ConnectivityStatus.UNKNOWN, connectivityStatus(true, false))
        assertEquals(ConnectivityStatus.UNAVAILABLE, connectivityStatus(false, true))
        assertEquals(ConnectivityStatus.UNAVAILABLE, connectivityStatus(false, false))
    }

    @Test
    fun observesCurrentStatusAndReleasesCallbackOnCancellation() =
        runTest {
            val source = FakeConnectivity()
            ConnectivityObserverImpl(source).observeConnectivity().test {
                assertEquals(ConnectivityStatus.UNKNOWN, awaitItem())
                source.available(WIFI)
                source.capabilities(WIFI, ConnectivityStatus.AVAILABLE)
                assertEquals(ConnectivityStatus.AVAILABLE, awaitItem())
                source.capabilities(WIFI, ConnectivityStatus.AVAILABLE)
                testScheduler.runCurrent()
                expectNoEvents()
                source.capabilities(WIFI, ConnectivityStatus.UNAVAILABLE)
                assertEquals(ConnectivityStatus.UNAVAILABLE, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            assertNull(source.listener)
        }

    @Test
    fun keepsNewDefaultNetworkDuringHandover() =
        runTest {
            val source = FakeConnectivity(ConnectivitySnapshot(WIFI, ConnectivityStatus.AVAILABLE))
            ConnectivityObserverImpl(source).observeConnectivity().test {
                assertEquals(ConnectivityStatus.AVAILABLE, awaitItem())
                source.available(MOBILE)
                source.capabilities(WIFI, ConnectivityStatus.UNAVAILABLE)
                source.lost(WIFI)
                source.capabilities(MOBILE, ConnectivityStatus.AVAILABLE)
                testScheduler.runCurrent()
                expectNoEvents()
                source.lost(MOBILE)
                assertEquals(ConnectivityStatus.UNAVAILABLE, awaitItem())
            }
        }

    @Test
    fun ignoresInitialSnapshotWhenNewerCapabilitiesArriveDuringRead() =
        runTest {
            val source =
                FakeConnectivity(ConnectivitySnapshot(null, ConnectivityStatus.UNAVAILABLE)) {
                    available(MOBILE)
                    capabilities(MOBILE, ConnectivityStatus.AVAILABLE)
                }
            ConnectivityObserverImpl(source).observeConnectivity().test {
                assertEquals(ConnectivityStatus.AVAILABLE, awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun awaitsCapabilitiesInsteadOfPublishingSnapshotOfOldNetwork() =
        runTest {
            val source =
                FakeConnectivity(ConnectivitySnapshot(WIFI, ConnectivityStatus.AVAILABLE)) {
                    available(MOBILE)
                }
            ConnectivityObserverImpl(source).observeConnectivity().test {
                expectNoEvents()
                source.capabilities(MOBILE, ConnectivityStatus.UNAVAILABLE)
                assertEquals(ConnectivityStatus.UNAVAILABLE, awaitItem())
            }
        }

    @Test
    fun ignoresInitialSnapshotWhenDefaultNetworkIsLostDuringRead() =
        runTest {
            val source =
                FakeConnectivity(ConnectivitySnapshot(WIFI, ConnectivityStatus.AVAILABLE)) {
                    available(WIFI)
                    lost(WIFI)
                }
            ConnectivityObserverImpl(source).observeConnectivity().test {
                assertEquals(ConnectivityStatus.UNAVAILABLE, awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun representsMissingPermissionAsUnknown() =
        runTest {
            val source =
                object : ConnectivitySource<String> {
                    override fun current(): ConnectivitySnapshot<String> = error("unexpected")

                    override fun register(listener: DefaultNetworkListener<String>): () -> Unit = throw SecurityException()
                }
            ConnectivityObserverImpl(source).observeConnectivity().test {
                assertEquals(ConnectivityStatus.UNKNOWN, awaitItem())
                awaitComplete()
            }
        }
}

private const val WIFI = "wifi"
private const val MOBILE = "mobile"

private class FakeConnectivity(
    private val initial: ConnectivitySnapshot<String> = ConnectivitySnapshot(null, ConnectivityStatus.UNKNOWN),
    private val duringRead: FakeConnectivity.() -> Unit = {},
) : ConnectivitySource<String> {
    var listener: DefaultNetworkListener<String>? = null
        private set

    override fun current(): ConnectivitySnapshot<String> {
        duringRead()
        return initial
    }

    override fun register(listener: DefaultNetworkListener<String>): () -> Unit {
        this.listener = listener
        return { this.listener = null }
    }

    fun available(network: String) = checkNotNull(listener).onAvailable(network)

    fun capabilities(
        network: String,
        status: ConnectivityStatus,
    ) = checkNotNull(listener).onCapabilitiesChanged(network, status)

    fun lost(network: String) = checkNotNull(listener).onLost(network)
}
