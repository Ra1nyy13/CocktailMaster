package io.github.ra1nyy13.cocktailmaster.domain.repository

import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.settings.AppSettings
import kotlinx.coroutines.flow.Flow

/** Постоянные настройки приложения с типизированными результатами чтения и записи. */
interface SettingsRepository {
    /** Наблюдает подтверждённые настройки. При ошибке источника подписку можно начать заново. */
    fun observe(): Flow<DomainResult<AppSettings>>

    /** Атомарно переключает сохранённое предпочтение тёмной темы. */
    suspend fun toggleDarkTheme(): DomainResult<Unit>

    /** Атомарно переключает предпочтение динамических цветов независимо от темы. */
    suspend fun toggleDynamicColors(): DomainResult<Unit>
}
