package io.github.ra1nyy13.cocktailmaster.data.device

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class ShakeRecognizerTest {
    private val recognizer = ShakeRecognizer()

    @Test
    fun stationaryAndTiltedGravityDoNotCount() {
        assertNull(recognizer.accept(GRAVITY, 0f, 0f, 0))
        assertNull(recognizer.accept(0f, -GRAVITY, 0f, 20_000_000))
        assertNull(recognizer.accept(GRAVITY * 0.6f, 0f, GRAVITY * 0.8f, 40_000_000))
        assertNull(recognizer.accept(-GRAVITY, 0f, 0f, 60_000_000))
    }

    @Test
    fun startsDisarmedAndTriggersAtInclusiveUpperThreshold() {
        assertNull(sample(1.9f, 0))
        assertNull(sample(1.2f, 20))
        assertNull(sample(1.799f, 40))
        assertEquals(1.8f, assertNotNull(sample(1.8f, 60)).intensity)
    }

    @Test
    fun ignoresAccelerationsBetweenFormerAndCurrentUpperThresholds() {
        assertNull(sample(1f, 0))
        assertNull(sample(1.5f, 20))
        assertNull(sample(1.6f, 40))
        assertNull(sample(1.7f, 60))
        assertNull(sample(1.799f, 80))
        assertNotNull(sample(1.8f, 100))
    }

    @Test
    fun requiresInclusiveLowerThresholdToRearmAfterOneImpulse() {
        assertNull(sample(1f, 0))
        assertNotNull(sample(1.8f, 20))
        assertNull(sample(1.9f, 300))
        assertNull(sample(1.201f, 320))
        assertNull(sample(1.9f, 340))
        assertNull(sample(1.2f, 360))
        assertNotNull(sample(1.9f, 380))
    }

    @Test
    fun appliesCooldownInNanosecondsAtTheBoundary() {
        sample(1f, 0)
        assertNotNull(sample(1.8f, 20))
        sample(1f, 40)
        assertNull(recognizer.accept(GRAVITY * 1.9f, 0f, 0f, 269_999_999))
        // Удержание высокого ускорения не становится новым событием после истечения интервала.
        assertNull(sample(1.9f, 270))

        val boundary = ShakeRecognizer()
        boundary.accept(GRAVITY, 0f, 0f, 0)
        assertNotNull(boundary.accept(GRAVITY * 1.8f, 0f, 0f, 20_000_000))
        boundary.accept(GRAVITY, 0f, 0f, 40_000_000)
        assertNotNull(boundary.accept(GRAVITY * 1.8f, 0f, 0f, 270_000_000))
    }

    @Test
    fun ignoresInvalidOrOutOfOrderSamples() {
        assertNull(sample(1f, 20))
        assertNull(sample(Float.NaN, 30))
        assertNull(sample(Float.POSITIVE_INFINITY, 40))
        assertNull(sample(2f, 10))
        assertNull(sample(2f, 20))
        assertNotNull(sample(2f, 60))
    }

    private fun sample(
        magnitude: Float,
        millis: Long,
    ) = recognizer.accept(GRAVITY * magnitude, 0f, 0f, millis * 1_000_000L)

    private companion object {
        const val GRAVITY = 9.80665f
    }
}
