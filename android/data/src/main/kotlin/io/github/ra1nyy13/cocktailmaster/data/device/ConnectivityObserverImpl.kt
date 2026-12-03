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

internal interface ConnectivitySource {
    fun current(): ConnectivityStatus

    fun register(onChange: () -> Unit): () -> Unit
}

internal class AndroidConnectivitySource(
    private val manager: ConnectivityManager?,
) : ConnectivitySource {
    override fun current(): ConnectivityStatus {
        val service = manager ?: return ConnectivityStatus.UNKNOWN
        val network = service.activeNetwork ?: return ConnectivityStatus.UNAVAILABLE
        val capabilities = service.getNetworkCapabilities(network) ?: return ConnectivityStatus.UNKNOWN
        return connectivityStatus(
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
        )
    }

    override fun register(onChange: () -> Unit): () -> Unit {
        val service = manager ?: return {}
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = onChange()

                override fun onLost(network: Network) = onChange()

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities,
                ) = onChange()
            }
        service.registerDefaultNetworkCallback(callback)
        return { service.unregisterNetworkCallback(callback) }
    }
}

internal fun connectivityStatus(
    internet: Boolean,
    validated: Boolean,
): ConnectivityStatus = if (internet && validated) ConnectivityStatus.AVAILABLE else ConnectivityStatus.UNAVAILABLE

internal class ConnectivityObserverImpl(
    private val source: ConnectivitySource,
) : ConnectivityObserver {
    override fun observeConnectivity() =
        callbackFlow {
            val lock = Any()

            fun emitCurrent() =
                synchronized(lock) {
                    val status =
                        try {
                            source.current()
                        } catch (_: SecurityException) {
                            ConnectivityStatus.UNKNOWN
                        }
                    trySend(status)
                    Unit
                }
            val unregister =
                try {
                    source.register(::emitCurrent)
                } catch (_: SecurityException) {
                    trySend(ConnectivityStatus.UNKNOWN)
                    close()
                    return@callbackFlow
                }
            try {
                emitCurrent()
                awaitClose()
            } finally {
                unregister()
            }
        }.buffer(Channel.CONFLATED).distinctUntilChanged()
}
