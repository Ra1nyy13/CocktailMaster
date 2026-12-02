package io.github.ra1nyy13.cocktailmaster.domain.device

import kotlinx.coroutines.flow.Flow

/** Распознанное встряхивание и его интенсивность, вычисленная адаптером датчика. */
data class ShakeEvent(
    val intensity: Float,
)

/** Источник распознанных событий встряхивания, независимый от платформы. */
interface ShakeDetector {
    /**
     * Передаёт распознанные во время подписки события в порядке поступления.
     * Окончание или отмена сбора прекращают наблюдение для текущего подписчика.
     */
    fun observeShakes(): Flow<ShakeEvent>
}
