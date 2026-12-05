package io.github.ra1nyy13.cocktailmaster.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.settings.AppSettings
import io.github.ra1nyy13.cocktailmaster.domain.repository.SettingsRepository
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

internal class SettingsRepositoryImpl(
    private val store: DataStore<Preferences>,
) : SettingsRepository {
    override fun observe(): Flow<DomainResult<AppSettings>> =
        store.data
            .map<Preferences, DomainResult<AppSettings>> { preferences ->
                DomainResult.Success(
                    AppSettings(
                        darkTheme = preferences[DARK_THEME] ?: defaults.darkTheme,
                        dynamicColors = preferences[DYNAMIC_COLORS] ?: defaults.dynamicColors,
                    ),
                )
            }.catch { error ->
                if (error !is IOException && error !is ClassCastException) throw error
                emit(settingsFailure())
            }

    override suspend fun toggleDarkTheme(): DomainResult<Unit> = toggle(DARK_THEME, defaults.darkTheme)

    override suspend fun toggleDynamicColors(): DomainResult<Unit> = toggle(DYNAMIC_COLORS, defaults.dynamicColors)

    private suspend fun toggle(
        key: Preferences.Key<Boolean>,
        default: Boolean,
    ): DomainResult<Unit> =
        try {
            store.edit { preferences -> preferences[key] = !(preferences[key] ?: default) }
            DomainResult.Success(Unit)
        } catch (_: IOException) {
            settingsFailure()
        } catch (_: ClassCastException) {
            settingsFailure()
        }

    private companion object {
        val defaults = AppSettings()
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
    }
}

private suspend fun settingsFailure(): DomainResult.Failure {
    currentCoroutineContext().ensureActive()
    return DomainResult.Failure(DomainError.Storage)
}
