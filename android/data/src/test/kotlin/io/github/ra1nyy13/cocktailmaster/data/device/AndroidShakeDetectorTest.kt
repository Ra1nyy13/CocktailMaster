package io.github.ra1nyy13.cocktailmaster.data.device

import app.cash.turbine.test
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationException
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationFailure
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
internal class AndroidShakeDetectorTest {
    @Test
    fun registersOnlyWhileCollectedAtFiftyHertzAndUnregistersOnCancellation() =
        runTest {
            val source = FakeAccelerometer()
            val flow = AndroidShakeDetector(source).observeShakes()
            assertEquals(0, source.registrations)

            flow.test {
                runCurrent()
                assertEquals(1, source.registrations)
                assertEquals(20_000, source.periodMicros)
                source.sample(9.8f, 0L)
                source.sample(19f, 20_000_000L)
                assertEquals(19f / 9.80665f, awaitItem().intensity, 0.0001f)
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(1, source.unregistrations)
        }

    @Test
    fun completingDownstreamAlsoUnregistersAndNextSubscriptionStartsDisarmed() =
        runTest {
            val source = FakeAccelerometer()
            val flow = AndroidShakeDetector(source).observeShakes()
            repeat(2) {
                val event = async { flow.first() }
                runCurrent()
                source.sample(19f, 0L)
                source.sample(9.8f, 20_000_000L)
                source.sample(18f, 40_000_000L)
                assertEquals(18f / 9.80665f, event.await().intensity, 0.0001f)
            }
            assertEquals(2, source.registrations)
            assertEquals(2, source.unregistrations)
        }

    @Test
    fun missingSensorIsReportedAsTypedFailure() =
        runTest {
            AndroidShakeDetector { _, _ -> AccelerometerRegistration.Missing }.observeShakes().test {
                assertEquals(ShakeObservationFailure.SensorUnavailable, assertIs<ShakeObservationException>(awaitError()).failure)
            }
        }

    @Test
    fun rejectedRegistrationIsReportedAsTypedFailure() =
        runTest {
            AndroidShakeDetector { _, _ -> AccelerometerRegistration.Rejected }.observeShakes().test {
                assertEquals(ShakeObservationFailure.RegistrationFailed, assertIs<ShakeObservationException>(awaitError()).failure)
            }
        }

    @Test
    fun platformRegistrationExceptionIsPreservedAsFailureCause() =
        runTest {
            val error = SecurityException()
            AndroidShakeDetector { _, _ -> throw error }.observeShakes().test {
                val failure = assertIs<ShakeObservationException>(awaitError())
                assertEquals(ShakeObservationFailure.RegistrationFailed, failure.failure)
                assertSame(error, failure.cause)
            }
        }

    private class FakeAccelerometer : Accelerometer {
        var registrations = 0
            private set
        var unregistrations = 0
            private set
        var periodMicros = 0
            private set
        private var callback: ((Float, Float, Float, Long) -> Unit)? = null

        override fun register(
            periodMicros: Int,
            onSample: (Float, Float, Float, Long) -> Unit,
        ): AccelerometerRegistration {
            check(callback == null)
            this.periodMicros = periodMicros
            registrations++
            callback = onSample
            return AccelerometerRegistration.Active {
                check(callback === onSample)
                callback = null
                unregistrations++
            }
        }

        fun sample(
            x: Float,
            timestamp: Long,
        ) = assertNotNull(callback).invoke(x, 0f, 0f, timestamp)
    }
}
