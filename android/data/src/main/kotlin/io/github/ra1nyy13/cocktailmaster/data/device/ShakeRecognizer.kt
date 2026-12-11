package io.github.ra1nyy13.cocktailmaster.data.device

import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeEvent
import kotlin.math.sqrt

private const val EARTH_GRAVITY = 9.80665
private const val TRIGGER_G = 1.5f
private const val REARM_G = 1.2f
private const val COOLDOWN_NANOS = 250_000_000L

/** Распознаёт один импульс после возврата к нижнему порогу и учитывает интервал между событиями. */
internal class ShakeRecognizer {
    private var armed = false
    private var lastSample = -1L
    private var lastShake: Long? = null

    /** Принимает отсчёт в м/с² с монотонной меткой времени датчика в наносекундах. */
    fun accept(
        x: Float,
        y: Float,
        z: Float,
        timestampNanos: Long,
    ): ShakeEvent? {
        val magnitude = (sqrt(x.toDouble() * x + y.toDouble() * y + z.toDouble() * z) / EARTH_GRAVITY).toFloat()
        if (!magnitude.isFinite() || timestampNanos <= lastSample) return null
        lastSample = timestampNanos
        if (magnitude <= REARM_G) armed = true
        if (!armed || magnitude < TRIGGER_G) return null

        // Даже импульс внутри интервала требует нового возврата к нижнему порогу.
        armed = false
        if (lastShake?.let { timestampNanos - it < COOLDOWN_NANOS } == true) return null
        lastShake = timestampNanos
        return ShakeEvent(magnitude)
    }
}
