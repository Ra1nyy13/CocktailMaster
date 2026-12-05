package io.github.ra1nyy13.cocktailmaster.presentation

import androidx.annotation.MainThread
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.settings.AppSettings
import io.github.ra1nyy13.cocktailmaster.domain.repository.SettingsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/** Снимок экрана настроек с последними подтверждёнными значениями и состоянием операций. */
internal data class SettingsUiState(
    val settings: AppSettings? = null,
    val loading: Boolean = true,
    val pendingWrites: Int = 0,
    val readError: DomainError? = null,
    val writeError: DomainError? = null,
) {
    val saving: Boolean get() = pendingWrites > 0
    val canChange: Boolean get() = settings != null && !loading && readError == null
}

/** Применяет только настройки, подтверждённые потоком хранилища. */
@HiltViewModel
internal class SettingsViewModel
    @Inject
    constructor(
        private val repository: SettingsRepository,
    ) : ViewModel() {
        private val state = MutableStateFlow(SettingsUiState())
        val uiState = state.asStateFlow()
        private val writes = Mutex()
        private var observation: Job? = null

        init {
            observeSettings()
        }

        /** Ставит переключение темы в очередь сохранения. */
        @MainThread
        fun toggleTheme() = enqueue(repository::toggleDarkTheme)

        /** Ставит переключение динамических цветов в очередь сохранения. */
        @MainThread
        fun toggleDynamicColors() = enqueue(repository::toggleDynamicColors)

        /** Создаёт новую подписку после ошибки чтения. */
        @MainThread
        fun retryRead() {
            if (state.value.readError != null) observeSettings()
        }

        private fun observeSettings() {
            observation?.cancel()
            state.update { it.copy(loading = true, readError = null) }
            observation =
                viewModelScope.launch {
                    repository.observe().collect { result ->
                        state.update {
                            when (result) {
                                is DomainResult.Success -> it.copy(settings = result.data, loading = false, readError = null)
                                is DomainResult.Failure -> it.copy(loading = false, readError = result.error)
                            }
                        }
                    }
                }
        }

        private fun enqueue(toggle: suspend () -> DomainResult<Unit>) {
            if (!state.value.canChange) return
            state.update { it.copy(pendingWrites = it.pendingWrites + 1, writeError = null) }
            viewModelScope.launch {
                writes.withLock {
                    val failure = toggle() as? DomainResult.Failure
                    state.update { it.copy(pendingWrites = it.pendingWrites - 1, writeError = failure?.error) }
                }
            }
        }
    }
