package io.github.ra1nyy13.cocktailmaster.data.device

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityObserver
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityStatus
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

internal interface ConnectivitySource<N : Any> {
    fun current(): ConnectivitySnapshot<N>

    fun register(listener: DefaultNetworkListener<N>): () -> Unit
}

internal data class ConnectivitySnapshot<N : Any>(
    val network: N?,
    val status: ConnectivityStatus,
)

internal interface DefaultNetworkListener<N : Any> {
    fun onAvailable(network: N)

    fun onCapabilitiesChanged(
        network: N,
        status: ConnectivityStatus,
    )

    fun onLost(network: N)
}

internal class AndroidConnectivitySource(
    private val manager: ConnectivityManager?,
) : ConnectivitySource<Network> {
    override fun current(): ConnectivitySnapshot<Network> {
        val service = manager ?: return ConnectivitySnapshot(null, ConnectivityStatus.UNKNOWN)
        val network = service.activeNetwork ?: return ConnectivitySnapshot(null, ConnectivityStatus.UNAVAILABLE)
        val status = service.getNetworkCapabilities(network)?.toStatus() ?: ConnectivityStatus.UNKNOWN
        return ConnectivitySnapshot(network, status)
    }

    override fun register(listener: DefaultNetworkListener<Network>): () -> Unit {
        val service = manager ?: return {}
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = listener.onAvailable(network)

                override fun onLost(network: Network) = listener.onLost(network)

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities,
                ) = listener.onCapabilitiesChanged(network, networkCapabilities.toStatus())
            }
        service.registerDefaultNetworkCallback(callback)
        return { service.unregisterNetworkCallback(callback) }
    }

    private fun NetworkCapabilities.toStatus(): ConnectivityStatus =
        connectivityStatus(
            hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
        )
}

internal fun connectivityStatus(
    internet: Boolean,
    validated: Boolean,
): ConnectivityStatus =
    when {
        !internet -> ConnectivityStatus.UNAVAILABLE
        validated -> ConnectivityStatus.AVAILABLE
        else -> ConnectivityStatus.UNKNOWN
    }

internal class ConnectivityObserverImpl<N : Any>(
    private val source: ConnectivitySource<N>,
) : ConnectivityObserver {
    override fun observeConnectivity() =
        callbackFlow {
            val lock = Any()
            var activeNetwork: N? = null
            var receivedCallback = false

            val listener =
                object : DefaultNetworkListener<N> {
                    override fun onAvailable(network: N) {
                        synchronized(lock) {
                            receivedCallback = true
                            activeNetwork = network
                            // На API 26+ возможности новой сети придут следующим событием.
                        }
                    }

                    override fun onCapabilitiesChanged(
                        network: N,
                        status: ConnectivityStatus,
                    ) {
                        synchronized(lock) {
                            if (network == activeNetwork) {
                                receivedCallback = true
                                trySend(status)
                            }
                        }
                    }

                    override fun onLost(network: N) {
                        synchronized(lock) {
                            if (network == activeNetwork) {
                                receivedCallback = true
                                activeNetwork = null
                                trySend(ConnectivityStatus.UNAVAILABLE)
                            }
                        }
                    }
                }
            val unregister =
                try {
                    source.register(listener)
                } catch (_: SecurityException) {
                    trySend(ConnectivityStatus.UNKNOWN)
                    close()
                    return@callbackFlow
                }
            try {
                val snapshot =
                    try {
                        source.current()
                    } catch (_: SecurityException) {
                        ConnectivitySnapshot(null, ConnectivityStatus.UNKNOWN)
                    }
                synchronized(lock) {
                    if (!receivedCallback) {
                        activeNetwork = snapshot.network
                        trySend(snapshot.status)
                    }
                }
                awaitClose()
            } finally {
                unregister()
            }
        }.buffer(Channel.CONFLATED).distinctUntilChanged()
}
