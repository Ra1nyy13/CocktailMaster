package io.github.ra1nyy13.cocktailmaster.data.device

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeDetector
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeEvent
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationException
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationFailure
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private const val SAMPLING_PERIOD_MICROS = 20_000

internal fun interface Accelerometer {
    fun register(
        periodMicros: Int,
        onSample: (Float, Float, Float, Long) -> Unit,
    ): AccelerometerRegistration
}

internal sealed interface AccelerometerRegistration {
    data object Missing : AccelerometerRegistration

    data object Rejected : AccelerometerRegistration

    data class Active(
        val unregister: () -> Unit,
    ) : AccelerometerRegistration
}

/** Адаптирует системный акселерометр к холодному потоку событий встряхивания. */
internal class AndroidShakeDetector(
    private val accelerometer: Accelerometer,
) : ShakeDetector {
    /** Получает акселерометр из системного сервиса приложения. */
    constructor(context: Context) : this(SensorManagerAccelerometer(context))

    /** Регистрирует слушатель на время сбора и освобождает его при закрытии потока. */
    override fun observeShakes(): Flow<ShakeEvent> =
        callbackFlow {
            val recognizer = ShakeRecognizer()
            val registration =
                try {
                    accelerometer.register(SAMPLING_PERIOD_MICROS) { x, y, z, time ->
                        recognizer.accept(x, y, z, time)?.let { trySend(it) }
                    }
                } catch (error: RuntimeException) {
                    close(ShakeObservationException(ShakeObservationFailure.RegistrationFailed, error))
                    return@callbackFlow
                }
            when (registration) {
                AccelerometerRegistration.Missing -> close(ShakeObservationException(ShakeObservationFailure.SensorUnavailable))
                AccelerometerRegistration.Rejected -> close(ShakeObservationException(ShakeObservationFailure.RegistrationFailed))
                is AccelerometerRegistration.Active -> awaitClose(registration.unregister)
            }
        }
}

private class SensorManagerAccelerometer(
    private val context: Context,
) : Accelerometer {
    override fun register(
        periodMicros: Int,
        onSample: (Float, Float, Float, Long) -> Unit,
    ): AccelerometerRegistration {
        val manager = context.getSystemService(SensorManager::class.java) ?: return AccelerometerRegistration.Missing
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return AccelerometerRegistration.Missing
        val listener =
            object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val values = event.values
                    onSample(values[0], values[1], values[2], event.timestamp)
                }

                override fun onAccuracyChanged(
                    sensor: Sensor?,
                    accuracy: Int,
                ) = Unit
            }
        return if (manager.registerListener(listener, sensor, periodMicros)) {
            AccelerometerRegistration.Active { manager.unregisterListener(listener) }
        } else {
            AccelerometerRegistration.Rejected
        }
    }
}
