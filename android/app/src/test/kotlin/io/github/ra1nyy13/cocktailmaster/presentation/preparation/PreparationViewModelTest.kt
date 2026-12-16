package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.lifecycle.viewModelScope
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationFailure
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationPlan
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.BuildPreparationSequenceUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.ObserveShakingUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ElapsedClock
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.fixtureId
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.recipeFixture
import io.github.ra1nyy13.cocktailmaster.presentation.library.externalRecipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class PreparationViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val detector = FakeShakeDetector()
    private val model = model(detector)
    private val recipe = externalRecipe().copy(method = PreparationMethod.SHAKE)
    private val state get() = checkNotNull(model.uiState.value)
    private val shake get() = checkNotNull(state.shake)

    @BeforeTest
    fun setMain() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun resetMain() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun subscribesOnlyWhenTheValidatedShakeStageIsStarted() =
        runTest(dispatcher) {
            for (method in listOf(PreparationMethod.STIR, PreparationMethod.BUILD, null)) {
                val unsupported = model(detector)
                unsupported.open(recipe.copy(method = method))
                unsupported.setMode(PlaybackMode.AUTOMATIC)
                val playback = backgroundScope.launch { unsupported.observeWhileResumed() }
                tick(12_000)
                assertTrue(checkNotNull(unsupported.uiState.value).finished)
                assertNull(unsupported.uiState.value?.shake)
                assertEquals(0, detector.registrations)
                playback.cancel()
            }
            model.open(recipe)
            model.setMode(PlaybackMode.AUTOMATIC)
            backgroundScope.launch { model.observeWhileResumed() }
            tick(8_749)
            assertEquals(0, detector.registrations)
            tick(1)
            assertEquals(1, detector.activeListeners)
            assertEquals(1, detector.registrations)
        }

    @Test
    fun sixEventsOfAnyIntensityCompleteAndReleaseSensor() =
        runTest(dispatcher) {
            startStage()
            listOf(1.5f, 4f, 1.6f, 2f, 100f).forEachIndexed { index, intensity ->
                detector.emit(intensity)
                runCurrent()
                assertEquals(index + 1, shake.count)
            }
            detector.emit(1.51f)
            runCurrent()
            assertEquals(ShakePhase.Complete, shake.phase)
            assertEquals(0, detector.activeListeners)
            tick(749)
            assertEquals(2, state.index)
            tick(1)
            assertTrue(state.finished)
            assertEquals(0, detector.activeListeners)
            detector.emit(3f)
            model.shakeOnScreen()
            model.skipShake()
            runCurrent()
            assertTrue(state.finished)
            assertEquals(1, detector.registrations)
        }

    @Test
    fun keepsProgressAndDropsEventsBetweenResumedSubscriptions() =
        runTest(dispatcher) {
            val foreground = startStage()
            detector.emit()
            runCurrent()
            foreground.cancel()
            runCurrent()
            assertEquals(0, detector.activeListeners)
            detector.emit()
            model.open(recipe)
            backgroundScope.launch { model.observeWhileResumed() }
            runCurrent()
            assertEquals(1, shake.count)
            assertEquals(1, detector.activeListeners)
            assertEquals(2, detector.registrations)
            assertEquals(1, detector.peakListeners)
            detector.emit()
            runCurrent()
            assertEquals(2, shake.count)
        }

    @Test
    fun onScreenMixingKeepsPriorProgressAndFinishesThreeSecondsAfterOneStart() =
        runTest(dispatcher) {
            val foreground = startStage()
            repeat(2) { detector.emit() }
            runCurrent()
            model.shakeOnScreen()
            detector.emit(3f)
            model.shakeOnScreen()
            runCurrent()
            assertEquals(ShakePhase.OnScreen, shake.phase)
            assertEquals(2, shake.count)
            assertEquals(0, detector.activeListeners)

            foreground.cancel()
            tick(749)
            assertEquals(2, shake.count)
            tick(1)
            assertEquals(3, shake.count)
            tick(2_249)
            assertEquals(5, shake.count)
            tick(1)
            assertEquals(ShakePhase.Complete, shake.phase)
            assertEquals(2, state.index)
            backgroundScope.launch { model.observeWhileResumed() }
            tick(749)
            assertEquals(2, state.index)
            tick(1)
            assertTrue(state.finished)
            assertEquals(1, detector.registrations)
        }

    @Test
    fun skippingPhysicalMixingReleasesSensorAndCompletesOnlyTheStage() =
        runTest(dispatcher) {
            openStructured(MixingMethod.SHAKE)
            tick(4_250)
            assertEquals(1, detector.activeListeners)
            model.skipShake()
            runCurrent()
            assertEquals(ShakePhase.Complete, shake.phase)
            assertEquals(0, detector.activeListeners)
            tick(750)
            assertEquals(2, state.index)
            assertEquals(IngredientAction.SLICE, (state.step as PreparationStep.IngredientStep).action)
            assertEquals(0, detector.activeListeners)
            tick(4_250)
            assertEquals(0, shake.count)
            assertEquals(2, detector.registrations)
        }

    @Test
    fun skippingOnScreenMixingStopsItsTimer() =
        runTest(dispatcher) {
            val foreground = startStage()
            model.shakeOnScreen()
            tick(500)
            assertEquals(1, shake.count)
            foreground.cancel()
            model.skipShake()
            tick(3_000)
            assertEquals(ShakeUiState(ShakePhase.Complete, REQUIRED_SHAKES), shake)
        }

    @Test
    fun typedSensorFailuresKeepScreenMixingAvailable() =
        runTest(dispatcher) {
            for (failure in ShakeObservationFailure.entries) {
                val unavailable = FakeShakeDetector().apply { this.failure = failure }
                val preparation = model(unavailable)
                val playback = backgroundScope.launch { preparation.observeWhileResumed() }
                preparation.open(recipe)
                preparation.setMode(PlaybackMode.AUTOMATIC)
                tick(8_750)
                assertEquals(ShakeUiState(sensorFailure = failure), preparation.uiState.value?.shake)
                preparation.shakeOnScreen()
                tick(3_000)
                assertEquals(
                    ShakePhase.Complete,
                    preparation.uiState.value
                        ?.shake
                        ?.phase,
                )
                tick(750)
                assertTrue(checkNotNull(preparation.uiState.value).finished)
                assertEquals(1, unavailable.registrations)
                assertEquals(0, unavailable.activeListeners)
                playback.cancel()
                preparation.viewModelScope.cancel()
            }
        }

    @Test
    fun structuredStirsKeepExactOrderIncludingActionsAfterMixing() =
        runTest(dispatcher) {
            val (expected) = openStructured(MixingMethod.STIR)
            assertEquals(expected, state.steps)
            expected.forEachIndexed { index, step ->
                assertEquals(step, state.step)
                val duration = listOf(3_500L, 4_000L, 3_500L, 4_000L, 4_000L, 4_000L, 3_500L)[index]
                tick(duration - 1)
                assertEquals(index, state.index)
                tick(1)
            }
            assertTrue(state.finished)
            assertEquals(0, detector.registrations)
        }

    @Test
    fun partialTimerPausesInBackgroundAndInSkipDialog() =
        runTest(dispatcher) {
            val (_, playback) = openStructured(MixingMethod.STIR)
            tick(3_700)
            assertEquals(1, state.index)
            playback.cancel()
            tick(8_000)
            assertEquals(200L, state.elapsedMillis)
            backgroundScope.launch { model.observeWhileResumed() }
            tick(600)
            model.requestSkip()
            tick(6_000)
            assertEquals(800L, state.elapsedMillis)
            model.cancelSkip()
            tick(3_199)
            assertEquals(1, state.index)
            tick(1)
            assertEquals(2, state.index)
        }

    @Test
    fun dialogPausesSensorAndScreenClockAndConfirmCancelsRun() =
        runTest(dispatcher) {
            startStage()
            detector.emit()
            model.requestSkip()
            runCurrent()
            assertEquals(0, detector.activeListeners)
            assertEquals(0, shake.count)
            model.cancelSkip()
            runCurrent()
            model.shakeOnScreen()
            tick(1_000)
            model.requestSkip()
            tick(8_000)
            assertEquals(2, shake.count)
            model.confirmSkip()
            tick(3_000)
            assertTrue(state.finished)
            model.restart(recipe)
            tick(3_999)
            assertEquals(0, state.index)
        }

    private fun model(source: FakeShakeDetector) =
        PreparationViewModel(
            BuildPreparationSequenceUseCase(),
            ObserveShakingUseCase(source),
            ElapsedClock { dispatcher.scheduler.currentTime },
        )

    private fun TestScope.startStage(): Job {
        model.open(recipe)
        model.setMode(PlaybackMode.AUTOMATIC)
        val playback = backgroundScope.launch { model.observeWhileResumed() }
        tick(8_750)
        return playback
    }

    private fun TestScope.openStructured(method: MixingMethod): Pair<List<PreparationStep>, Job> {
        val generated = recipeFixture(listOf(fixtureId(1), fixtureId(2)))
        val (first, second) = generated.ingredients
        val steps =
            listOf(
                PreparationStep.IngredientStep(first.id, IngredientAction.SQUEEZE),
                PreparationStep.MixingStep(method),
                PreparationStep.IngredientStep(second.id, IngredientAction.SLICE),
                PreparationStep.MixingStep(method),
                PreparationStep.IngredientStep(first.id, IngredientAction.ADD),
                PreparationStep.IngredientStep(second.id, IngredientAction.ADD),
                PreparationStep.IngredientStep(second.id, IngredientAction.MUDDLE),
            )
        val preparation = if (method == MixingMethod.SHAKE) PreparationMethod.SHAKE else PreparationMethod.STIR
        model.open(generated.copy(method = preparation, plan = PreparationPlan.StructuredPlan(steps)))
        model.setMode(PlaybackMode.AUTOMATIC)
        val playback = backgroundScope.launch { model.observeWhileResumed() }
        runCurrent()
        return steps to playback
    }

    private fun TestScope.tick(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }
}
