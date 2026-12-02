package io.github.ra1nyy13.cocktailmaster.domain.fake

import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeDetector
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.flow

internal class FakeShakeDetector : ShakeDetector {
    private val events = Channel<ShakeEvent>(Channel.UNLIMITED)
    val listening = CompletableDeferred<Unit>()
    val stopped = CompletableDeferred<Unit>()

    override fun observeShakes() =
        flow {
            listening.complete(Unit)
            try {
                for (event in events) emit(event)
            } finally {
                stopped.complete(Unit)
            }
        }

    suspend fun emit(event: ShakeEvent) = events.send(event)

    fun close() {
        events.close()
    }
}
