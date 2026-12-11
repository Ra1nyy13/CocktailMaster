package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.lifecycle.viewModelScope
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationFailure
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationMethod
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.BuildPreparationSequenceUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.ObserveShakingUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.library.externalRecipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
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

@OptIn(ExperimentalCoroutinesApi::class)
internal class PreparationViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val detector = FakeShakeDetector()
    private val model = PreparationViewModel(BuildPreparationSequenceUseCase(), ObserveShakingUseCase(detector))
    private val recipe = externalRecipe().copy(method = PreparationMethod.SHAKE)
    private val state get() = checkNotNull(model.shake.value)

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
            val unsupported = PreparationViewModel(BuildPreparationSequenceUseCase(), ObserveShakingUseCase(detector))
            unsupported.open(recipe.copy(method = PreparationMethod.STIR))
            backgroundScope.launch { unsupported.observeWhileResumed() }
            unsupported.startShake()
            runCurrent()
            assertNull(unsupported.shake.value)

            model.open(recipe)
            backgroundScope.launch { model.observeWhileResumed() }
            runCurrent()
            assertEquals(ShakePhase.NotStarted, state.phase)
            assertEquals(0, detector.registrations)
            model.startShake()
            model.startShake()
            runCurrent()
            assertEquals(1, detector.activeListeners)
            assertEquals(1, detector.registrations)
        }

    @Test
    fun sixEventsOfAnyIntensityCompleteAndReleaseSensor() =
        runTest(dispatcher) {
            startStage()
            backgroundScope.launch { model.observeWhileResumed() }
            runCurrent()
            listOf(1.5f, 4f, 1.6f, 2f, 100f, 1.51f).forEachIndexed { index, intensity ->
                detector.emit(intensity)
                runCurrent()
                assertEquals(index + 1, state.count)
                val phase = if (index == 5) ShakePhase.Complete else ShakePhase.Listening
                assertEquals(phase, state.phase)
            }
            assertEquals(0, detector.activeListeners)
            detector.emit(3f)
            model.startShake()
            model.shakeOnScreen()
            model.skipShake()
            runCurrent()
            assertEquals(ShakeUiState(ShakePhase.Complete, REQUIRED_SHAKES), state)
            assertEquals(1, detector.registrations)
        }

    @Test
    fun keepsProgressAndDropsEventsBetweenResumedSubscriptions() =
        runTest(dispatcher) {
            startStage()
            val foreground = backgroundScope.launch { model.observeWhileResumed() }
            runCurrent()
            detector.emit()
            runCurrent()
            foreground.cancel()
            runCurrent()
            assertEquals(0, detector.activeListeners)
            detector.emit()
            model.open(recipe)
            backgroundScope.launch { model.observeWhileResumed() }
            runCurrent()
            assertEquals(1, state.count)
            assertEquals(1, detector.activeListeners)
            assertEquals(2, detector.registrations)
            assertEquals(1, detector.peakListeners)
            detector.emit()
            runCurrent()
            assertEquals(2, state.count)
        }

    @Test
    fun onScreenMixingKeepsPriorProgressAndFinishesThreeSecondsAfterOneStart() =
        runTest(dispatcher) {
            startStage()
            val foreground = backgroundScope.launch { model.observeWhileResumed() }
            runCurrent()
            repeat(2) { detector.emit() }
            runCurrent()
            model.shakeOnScreen()
            detector.emit(3f)
            model.shakeOnScreen()
            runCurrent()
            assertEquals(ShakePhase.OnScreen, state.phase)
            assertEquals(2, state.count)
            assertEquals(0, detector.activeListeners)

            foreground.cancel()
            advanceTimeBy(749)
            assertEquals(2, state.count)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(3, state.count)

            backgroundScope.launch { model.observeWhileResumed() }
            model.open(recipe)
            model.shakeOnScreen()
            advanceTimeBy(2_249)
            runCurrent()
            assertEquals(5, state.count)
            assertEquals(ShakePhase.OnScreen, state.phase)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(ShakeUiState(ShakePhase.Complete, REQUIRED_SHAKES), state)
            assertEquals(1, detector.registrations)
        }

    @Test
    fun skippingPhysicalMixingReleasesSensorAndCompletesOnlyTheStage() =
        runTest(dispatcher) {
            startStage()
            backgroundScope.launch { model.observeWhileResumed() }
            runCurrent()
            model.skipShake()
            runCurrent()
            assertEquals(ShakeUiState(ShakePhase.Complete, REQUIRED_SHAKES), state)
            assertEquals(0, detector.activeListeners)
            assertEquals(1, detector.registrations)
        }

    @Test
    fun skippingOnScreenMixingStopsItsTimer() =
        runTest(dispatcher) {
            startStage()
            model.shakeOnScreen()
            advanceTimeBy(500)
            runCurrent()
            assertEquals(1, state.count)
            model.skipShake()
            runCurrent()
            assertEquals(ShakeUiState(ShakePhase.Complete, REQUIRED_SHAKES), state)
            advanceTimeBy(3_000)
            runCurrent()
            assertEquals(ShakeUiState(ShakePhase.Complete, REQUIRED_SHAKES), state)
        }

    @Test
    fun typedSensorFailuresKeepScreenMixingAvailable() =
        runTest(dispatcher) {
            for (failure in ShakeObservationFailure.entries) {
                val unavailable = FakeShakeDetector().apply { this.failure = failure }
                val preparation = PreparationViewModel(BuildPreparationSequenceUseCase(), ObserveShakingUseCase(unavailable))
                try {
                    preparation.open(recipe)
                    preparation.startShake()
                    backgroundScope.launch { preparation.observeWhileResumed() }
                    runCurrent()
                    assertEquals(ShakeUiState(ShakePhase.Listening, sensorFailure = failure), preparation.shake.value)
                    preparation.shakeOnScreen()
                    advanceTimeBy(3_000)
                    runCurrent()
                    assertEquals(ShakeUiState(ShakePhase.Complete, REQUIRED_SHAKES, failure), preparation.shake.value)
                    assertEquals(1, unavailable.registrations)
                    assertEquals(0, unavailable.activeListeners)
                } finally {
                    preparation.viewModelScope.cancel()
                }
            }
        }

    private fun startStage() {
        model.open(recipe)
        model.startShake()
    }
}
