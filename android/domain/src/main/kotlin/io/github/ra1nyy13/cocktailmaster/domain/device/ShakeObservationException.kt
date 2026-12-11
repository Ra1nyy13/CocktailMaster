package io.github.ra1nyy13.cocktailmaster.domain.device

/** Причина, по которой источник не может начать наблюдение за встряхиваниями. */
enum class ShakeObservationFailure {
    SensorUnavailable,
    RegistrationFailed,
}

/** Завершает поток при недоступности источника без изменения контракта событий. */
class ShakeObservationException(
    val failure: ShakeObservationFailure,
    cause: Throwable? = null,
) : RuntimeException(failure.name, cause)
