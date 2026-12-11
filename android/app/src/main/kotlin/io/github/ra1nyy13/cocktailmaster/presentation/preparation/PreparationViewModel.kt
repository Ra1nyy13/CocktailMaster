package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationException
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationFailure
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.BuildPreparationSequenceUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.ObserveShakingUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

internal const val REQUIRED_SHAKES = 6
private const val SCREEN_SHAKE_MILLIS = 3_000L

/** Определяет доступные действия и единственный источник прогресса. */
internal enum class ShakePhase { NotStarted, Listening, OnScreen, Complete }

/** Описывает состояние одного этапа встряхивания. */
internal data class ShakeUiState(
    val phase: ShakePhase = ShakePhase.NotStarted,
    val count: Int = 0,
    val sensorFailure: ShakeObservationFailure? = null,
)

/** Хранит прогресс встряхивания в пределах маршрута приготовления. */
@HiltViewModel
internal class PreparationViewModel
    @Inject
    constructor(
        private val buildSequence: BuildPreparationSequenceUseCase,
        private val observeShaking: ObserveShakingUseCase,
    ) : ViewModel() {
        private val state = MutableStateFlow<ShakeUiState?>(null)
        val shake = state.asStateFlow()
        private var opened = false
        private var screenJob: Job? = null

        /** Выделяет этап SHAKE из проверенной последовательности рецепта. */
        fun open(recipe: CocktailRecipe) {
            if (opened) return
            opened = true
            val result = buildSequence(recipe) as? DomainResult.Success ?: return
            if (PreparationStep.MixingStep(MixingMethod.SHAKE) in result.data) {
                state.value = ShakeUiState()
            }
        }

        /** Активирует этап из предпросмотра рецепта. */
        fun startShake() {
            state.update { if (it?.phase == ShakePhase.NotStarted) it.copy(phase = ShakePhase.Listening) else it }
        }

        /** Собирает события в области RESUMED и освобождает источник при смене режима или отмене. */
        suspend fun observeWhileResumed() {
            state
                .map { it?.phase == ShakePhase.Listening && it.sensorFailure == null }
                .distinctUntilChanged()
                .collectLatest { listening ->
                    if (listening) {
                        observeShaking()
                            .catch { error ->
                                if (error !is ShakeObservationException) throw error
                                state.update { if (it?.phase == ShakePhase.Listening) it.copy(sensorFailure = error.failure) else it }
                            }.collect { advance(ShakePhase.Listening) }
                    }
                }
        }

        /** Продолжает текущий прогресс экранным смешиванием длительностью около трёх секунд. */
        fun shakeOnScreen() {
            val current = state.value ?: return
            if (current.phase != ShakePhase.Listening) return
            state.value = current.copy(phase = ShakePhase.OnScreen)
            val remaining = REQUIRED_SHAKES - current.count
            screenJob =
                viewModelScope.launch {
                    repeat(remaining) {
                        delay(SCREEN_SHAKE_MILLIS / remaining)
                        advance(ShakePhase.OnScreen)
                    }
                }
        }

        /** Завершает только этап встряхивания и отменяет оставшиеся экранные отсчёты. */
        fun skipShake() {
            val current = state.value ?: return
            if (current.phase != ShakePhase.Listening && current.phase != ShakePhase.OnScreen) return
            screenJob?.cancel()
            state.value = current.copy(phase = ShakePhase.Complete, count = REQUIRED_SHAKES)
        }

        private fun advance(source: ShakePhase) {
            state.update { current ->
                if (current?.phase != source) return@update current
                val count = current.count + 1
                current.copy(phase = if (count == REQUIRED_SHAKES) ShakePhase.Complete else source, count = count)
            }
        }
    }
