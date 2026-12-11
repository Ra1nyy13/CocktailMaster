package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeDetector
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeEvent
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationException
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationFailure
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

internal class FakeShakeDetector : ShakeDetector {
    private val events = MutableSharedFlow<ShakeEvent>(extraBufferCapacity = 16)
    var failure: ShakeObservationFailure? = null

    @Volatile
    var registrations = 0
        private set

    @Volatile
    var activeListeners = 0
        private set

    @Volatile
    var peakListeners = 0
        private set

    override fun observeShakes() =
        flow {
            registrations++
            failure?.let { throw ShakeObservationException(it) }
            activeListeners++
            peakListeners = maxOf(peakListeners, activeListeners)
            try {
                emitAll(events)
            } finally {
                activeListeners--
            }
        }

    fun emit(intensity: Float = 1.5f) {
        check(events.tryEmit(ShakeEvent(intensity)))
    }
}
