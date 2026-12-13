package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationException
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationFailure
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainResult
import io.github.ra1nyy13.cocktailmaster.domain.model.identity.InternalId
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.BuildPreparationSequenceUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.ObserveShakingUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ElapsedClock
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.SceneTiming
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

internal const val REQUIRED_SHAKES = 6
private const val SCREEN_SHAKE_MILLIS = 3_000L
private const val FRAME_MILLIS = 32L

/** Определяет источник прогресса текущего встряхивания. */
internal enum class ShakePhase { Listening, OnScreen, Complete }

/** Описывает состояние одного шага SHAKE. */
internal data class ShakeUiState(
    val phase: ShakePhase = ShakePhase.Listening,
    val count: Int = 0,
    val sensorFailure: ShakeObservationFailure? = null,
)

/** Параметры обычного сценария и экспериментальной рабочей сцены. */
internal enum class PlaybackProfile { STANDARD, WORKBENCH }

/** Режим перехода к следующему шагу по завершении анимации. */
internal enum class PlaybackMode { AUTOMATIC, MANUAL }

/** Снимок воспроизведения, включая точный порядок шагов, оставшийся прогресс и диалог пропуска. */
internal data class PreparationUiState(
    val recipe: CocktailRecipe,
    val steps: List<PreparationStep>,
    val run: Int,
    val index: Int = 0,
    val elapsedMillis: Long = 0L,
    val shake: ShakeUiState? = steps.firstOrNull().initialShake(),
    val confirmSkip: Boolean = false,
    val invalid: Boolean = false,
    val profile: PlaybackProfile = PlaybackProfile.STANDARD,
    val mode: PlaybackMode = if (profile == PlaybackProfile.WORKBENCH) PlaybackMode.MANUAL else PlaybackMode.AUTOMATIC,
    val paused: Boolean = false,
    val modalPlan: Boolean = false,
    val awaiting: Boolean = false,
    val diagnostic: Boolean = false,
    val shakerClosed: Boolean = false,
) {
    val step get() = steps.getOrNull(index)
    val finished get() = !invalid && index == steps.size
    val canPlay get() = !paused && !modalPlan && !confirmSkip
    val canUseShake get() = canPlay && !diagnostic && (profile == PlaybackProfile.STANDARD || shakerClosed)
    val actionDuration get() =
        step?.let { if (profile == PlaybackProfile.WORKBENCH) SceneTiming.duration(it) else it.durationMillis() }
            ?: 1L
    val ingredient
        get() =
            (step as? PreparationStep.IngredientStep)?.let { action ->
                recipe.ingredients.firstOrNull { InternalId.canonical(it.id) == InternalId.canonical(action.recipeIngredientId) }
            }
}

/** Возвращает длительность анимации ингредиента или экранного смешивания. */
internal fun PreparationStep.durationMillis(): Long =
    when (this) {
        is PreparationStep.IngredientStep -> if (action == IngredientAction.ADD) 1_200L else 1_500L
        is PreparationStep.MixingStep -> if (method == MixingMethod.STIR) 3_000L else SCREEN_SHAKE_MILLIS
    }

private fun PreparationStep?.initialShake(): ShakeUiState? =
    if (this == PreparationStep.MixingStep(MixingMethod.SHAKE)) ShakeUiState() else null

private data class StepKey(
    val run: Int,
    val index: Int,
)

private val PreparationUiState.key get() = StepKey(run, index)

private data class ActiveStep(
    val key: StepKey,
    val phase: ShakePhase?,
    val sensorFailure: ShakeObservationFailure?,
    val shakerClosed: Boolean,
    val awaiting: Boolean,
)

/** Управляет воспроизведением одного запуска, сохраняя состояние между пересозданиями экрана. */
@HiltViewModel
internal class PreparationViewModel
    @Inject
    constructor(
        private val buildSequence: BuildPreparationSequenceUseCase,
        private val observeShaking: ObserveShakingUseCase,
        private val clock: ElapsedClock,
    ) : ViewModel() {
        private val state = MutableStateFlow<PreparationUiState?>(null)
        val uiState = state.asStateFlow()
        private val foreground = Mutex()
        private var run = 0
        private var screenJob: Job? = null

        /** Начинает шаги после первой загрузки снимка. */
        fun open(
            recipe: CocktailRecipe,
            profile: PlaybackProfile = PlaybackProfile.STANDARD,
        ) {
            if (state.value == null) restart(recipe, profile)
        }

        /** Строит последовательность выбранной версии рецепта и начинает с первого шага. */
        fun restart(
            recipe: CocktailRecipe,
            profile: PlaybackProfile = state.value?.profile ?: PlaybackProfile.STANDARD,
        ) {
            screenJob?.cancel()
            run++
            state.value =
                when (val built = buildSequence(recipe)) {
                    is DomainResult.Success -> PreparationUiState(recipe, built.data, run, profile = profile)
                    is DomainResult.Failure -> PreparationUiState(recipe, emptyList(), run, invalid = true, profile = profile)
                }
        }

        /** Приостанавливает ввод или продолжает выбранный шаг с сохранённой позиции. */
        fun togglePause() {
            state.update { current ->
                current?.copy(
                    paused = !current.paused,
                    diagnostic = false,
                    elapsedMillis = if (current.diagnostic && current.shake != null) 0L else current.elapsedMillis,
                )
            }
        }

        /** Переключает режим перехода между шагами. */
        fun setMode(mode: PlaybackMode) {
            state.update { it?.copy(mode = mode) }
        }

        /** Приостанавливает воспроизведение и датчик на время модального плана. */
        fun setModalPlan(open: Boolean) {
            state.update { it?.copy(modalPlan = open) }
        }

        /** Переходит к выбранному шагу, сохраняя исходный рецепт. */
        fun selectStep(index: Int) {
            val current = state.value ?: return
            if (index in current.steps.indices) seek(current, index, PlaybackMode.MANUAL)
        }

        /** Повторяет выбранное действие с исходной сцены. */
        fun replayStep() {
            val current = state.value ?: return
            if (current.step != null) seek(current, current.index, current.mode)
        }

        /** Открывает следующий шаг или итог после завершения последнего. */
        fun advanceStep() {
            val current = state.value ?: return
            if (current.step == null) return
            if (current.index == current.steps.lastIndex && !current.awaiting) return
            seek(current, current.index + 1, PlaybackMode.MANUAL)
        }

        /** Удерживает выбранный диагностический кадр. Прокрутка SHAKE освобождает датчик. */
        fun scrub(elapsed: Long) {
            val current = state.value ?: return
            if (current.profile != PlaybackProfile.WORKBENCH || current.step == null) return
            screenJob?.cancel()
            run++
            state.value =
                current.copy(
                    run = run,
                    mode = PlaybackMode.MANUAL,
                    paused = true,
                    diagnostic = true,
                    awaiting = current.shake == null && elapsed >= current.actionDuration,
                    elapsedMillis = elapsed.coerceIn(0L, current.actionDuration),
                    shake = current.step.initialShake(),
                    shakerClosed = false,
                )
        }

        private fun seek(
            current: PreparationUiState,
            index: Int,
            mode: PlaybackMode,
        ) {
            screenJob?.cancel()
            run++
            state.value =
                current.copy(
                    run = run,
                    index = index,
                    mode = mode,
                    shake = current.steps.getOrNull(index).initialShake(),
                    elapsedMillis = 0L,
                    paused = false,
                    modalPlan = false,
                    awaiting = false,
                    diagnostic = false,
                    shakerClosed = false,
                )
        }

        /** Воспроизводит обычные шаги и читает датчик только в области RESUMED. */
        suspend fun observeWhileResumed() {
            foreground.withLock {
                state
                    .map { snapshot ->
                        snapshot?.takeIf { it.canPlay && it.step != null && (!it.awaiting || it.mode == PlaybackMode.AUTOMATIC) }?.let {
                            ActiveStep(it.key, it.shake?.phase, it.shake?.sensorFailure, it.shakerClosed, it.awaiting)
                        }
                    }.distinctUntilChanged()
                    .collectLatest { playback ->
                        if (playback == null) return@collectLatest
                        val (key, phase, failure, closed, awaiting) = playback
                        val current = current(key) ?: return@collectLatest
                        when {
                            awaiting -> next(key)
                            phase == null -> playTimer(key, current.actionDuration)
                            phase == ShakePhase.Listening && current.profile == PlaybackProfile.WORKBENCH && !closed ->
                                playTimer(key, SceneTiming.SHAKE_UNCAP, closingShaker = true)
                            phase == ShakePhase.Listening && failure == null -> listen(key)
                            phase == ShakePhase.Complete && current.profile == PlaybackProfile.WORKBENCH ->
                                playTimer(key, SceneTiming.SHAKE_UNCAP)
                            phase == ShakePhase.Complete -> next(key)
                        }
                    }
            }
        }

        /** Продолжает текущий прогресс экранным смешиванием длительностью три секунды. */
        fun shakeOnScreen() {
            val current = state.value ?: return
            val shake = current.shake ?: return
            if (!current.canUseShake || shake.phase != ShakePhase.Listening) return
            val key = current.key
            state.value = current.copy(shake = shake.copy(phase = ShakePhase.OnScreen))
            screenJob =
                viewModelScope.launch {
                    state
                        .map { it?.key == key && it.canUseShake && it.shake?.phase == ShakePhase.OnScreen }
                        .distinctUntilChanged()
                        .collectLatest { mixing -> if (mixing) playTimer(key, SCREEN_SHAKE_MILLIS, shake.count) }
                }
        }

        /** Завершает текущий SHAKE. Переход к следующему шагу выполняет область RESUMED. */
        fun skipShake() {
            val current = state.value ?: return
            if (!current.canUseShake || current.shake == null || current.shake.phase == ShakePhase.Complete) return
            screenJob?.cancel()
            state.value = current.completedShake()
        }

        /** Приостанавливает воспроизведение, пока открыт диалог пропуска. */
        fun requestSkip() {
            state.update { if (it?.step != null) it.copy(confirmSkip = true) else it }
        }

        /** Продолжает текущий шаг после отмены диалога. */
        fun cancelSkip() {
            state.update { it?.copy(confirmSkip = false) }
        }

        /** Завершает сценарий после подтверждения пропуска. */
        fun confirmSkip() {
            val current = state.value ?: return
            if (!current.confirmSkip) return
            screenJob?.cancel()
            state.value = current.copy(index = current.steps.size, shake = null, confirmSkip = false)
        }

        private fun current(key: StepKey) = state.value?.takeIf { it.key == key }

        private suspend fun listen(key: StepKey) {
            observeShaking()
                .catch { error ->
                    if (error !is ShakeObservationException) throw error
                    val current = current(key) ?: return@catch
                    val shake = current.shake ?: return@catch
                    if (current.canUseShake && shake.phase == ShakePhase.Listening) {
                        state.value = current.copy(shake = shake.copy(sensorFailure = error.failure))
                    }
                }.collect {
                    val current = current(key) ?: return@collect
                    val shake = current.shake ?: return@collect
                    if (current.canUseShake && shake.phase == ShakePhase.Listening) {
                        val count = shake.count + 1
                        state.value =
                            if (count == REQUIRED_SHAKES) current.completedShake() else current.copy(shake = shake.copy(count = count))
                    }
                }
        }

        private fun PreparationUiState.completedShake() =
            copy(
                shake = checkNotNull(shake).copy(phase = ShakePhase.Complete, count = REQUIRED_SHAKES),
                elapsedMillis = if (profile == PlaybackProfile.WORKBENCH) 0L else elapsedMillis,
            )

        private suspend fun playTimer(
            key: StepKey,
            duration: Long,
            initialShakes: Int? = null,
            closingShaker: Boolean = false,
        ) {
            val offset = current(key)?.elapsedMillis ?: return
            val started = clock.millis()
            var completed = false

            fun elapsed() = (offset + (clock.millis() - started).coerceAtLeast(0L)).coerceAtMost(duration)
            try {
                while (true) {
                    val current = current(key)?.takeIf { it.canPlay } ?: return
                    val elapsed = elapsed()
                    if (elapsed == duration) {
                        completed = true
                        when {
                            closingShaker -> state.value = current.copy(shakerClosed = true, elapsedMillis = 0L)
                            initialShakes != null -> state.value = timedSnapshot(current, elapsed, duration, initialShakes)
                            current.mode == PlaybackMode.MANUAL -> state.value = current.copy(elapsedMillis = elapsed, awaiting = true)
                            else -> next(key)
                        }
                        return
                    }
                    state.value = timedSnapshot(current, elapsed, duration, initialShakes)
                    val step = if (initialShakes == null) FRAME_MILLIS else duration / (REQUIRED_SHAKES - initialShakes)
                    delay(minOf(step - elapsed % step, duration - elapsed))
                }
            } finally {
                val current = current(key)
                if (!completed && current != null && (initialShakes == null || current.shake?.phase == ShakePhase.OnScreen)) {
                    state.value = timedSnapshot(current, elapsed(), duration, initialShakes, allowComplete = false)
                }
            }
        }

        private fun timedSnapshot(
            current: PreparationUiState,
            elapsed: Long,
            duration: Long,
            initialShakes: Int?,
            allowComplete: Boolean = true,
        ): PreparationUiState {
            val shake = current.shake
            if (initialShakes == null || shake == null) return current.copy(elapsedMillis = elapsed)
            val complete = elapsed == duration && allowComplete
            val count = initialShakes + ((REQUIRED_SHAKES - initialShakes) * elapsed / duration).toInt()
            return current.copy(
                elapsedMillis = if (complete && current.profile == PlaybackProfile.WORKBENCH) 0L else elapsed,
                shake =
                    shake.copy(
                        phase = if (complete) ShakePhase.Complete else ShakePhase.OnScreen,
                        count = if (complete) REQUIRED_SHAKES else count.coerceAtMost(REQUIRED_SHAKES - 1),
                    ),
            )
        }

        private fun next(key: StepKey) {
            val current = current(key)?.takeIf { it.canPlay } ?: return
            seek(current, current.index + 1, current.mode)
        }
    }
