package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.lifecycle.viewModelScope
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.BuildPreparationSequenceUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.ObserveShakingUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ElapsedClock
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ingredientList
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.recipeFixture
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.SceneTiming
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class WorkbenchPlaybackTest {
    private val dispatcher = StandardTestDispatcher()
    private val detector = FakeShakeDetector()
    private val recipe = recipeFixture(ingredientList.take(2).map { it.id })
    private val model =
        PreparationViewModel(
            BuildPreparationSequenceUseCase(),
            ObserveShakingUseCase(detector),
            ElapsedClock { dispatcher.scheduler.currentTime },
        )
    private val state get() = checkNotNull(model.uiState.value)

    @BeforeTest
    fun setMain() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun resetMain() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun manualWaitsByDefaultAndAutomaticStillAdvancesAtFourSeconds() =
        runTest(dispatcher) {
            model.open(recipe, PlaybackProfile.WORKBENCH)
            assertEquals(PlaybackMode.MANUAL, state.mode)
            backgroundScope.launch { model.observeWhileResumed() }
            tick(3_999)
            assertFalse(state.awaiting)
            tick(1)
            assertTrue(state.awaiting)
            tick(20_000)
            assertEquals(0, state.index)
            model.setMode(PlaybackMode.AUTOMATIC)
            runCurrent()
            assertEquals(1, state.index)
            tick(3_999)
            assertEquals(1, state.index)
            tick(1)
            assertEquals(2, state.index)
        }

    @Test
    fun workbenchDurationsFollowTheSelectedAction() {
        val ingredient = recipe.ingredients.first().id
        assertEquals(4_000L, SceneTiming.duration(PreparationStep.IngredientStep(ingredient, IngredientAction.ADD)))
        listOf(IngredientAction.SQUEEZE, IngredientAction.SLICE, IngredientAction.MUDDLE).forEach {
            assertEquals(3_500L, SceneTiming.duration(PreparationStep.IngredientStep(ingredient, it)))
        }
        assertEquals(4_000L, SceneTiming.duration(PreparationStep.MixingStep(MixingMethod.STIR)))
    }

    @Test
    fun pauseRewindAndReplayInvalidateThePriorTimer() =
        runTest(dispatcher) {
            model.open(recipe, PlaybackProfile.WORKBENCH)
            backgroundScope.launch { model.observeWhileResumed() }
            tick(3_999)
            model.togglePause()
            tick(20_000)
            assertEquals(3_999L, state.elapsedMillis)
            val original = state.run
            model.selectStep(1)
            runCurrent()
            assertTrue(state.run > original)
            assertEquals(PlaybackMode.MANUAL, state.mode)
            assertEquals(0L, state.elapsedMillis)
            tick(3_900)
            model.replayStep()
            tick(100)
            assertTrue(state.elapsedMillis in 64L..100L)
            assertFalse(state.awaiting)
            model.selectStep(0)
            model.scrub(3_000)
            val frame = state.run
            tick(20_000)
            assertTrue(state.diagnostic)
            assertEquals(3_000L, state.elapsedMillis)
            assertEquals(frame, state.run)
            model.togglePause()
            tick(1_000)
            assertTrue(state.awaiting)
        }

    @Test
    fun planReleasesSensorAndScreenShakeFinishesInBackground() =
        runTest(dispatcher) {
            model.open(recipe, PlaybackProfile.WORKBENCH)
            model.selectStep(2)
            val foreground = backgroundScope.launch { model.observeWhileResumed() }
            tick(SceneTiming.SHAKE_UNCAP - 1)
            assertEquals(0, detector.activeListeners)
            tick(1)
            assertTrue(state.shakerClosed)
            assertEquals(1, detector.activeListeners)
            detector.emit()
            runCurrent()
            model.setModalPlan(true)
            runCurrent()
            assertEquals(0, detector.activeListeners)
            detector.emit()
            tick(2_000)
            assertEquals(1, state.shake?.count)
            model.setModalPlan(false)
            runCurrent()
            assertEquals(1, detector.activeListeners)
            model.shakeOnScreen()
            model.shakeOnScreen()
            runCurrent()
            assertEquals(0, detector.activeListeners)
            foreground.cancel()
            tick(3_000)
            assertEquals(ShakePhase.Complete, state.shake?.phase)
            assertFalse(state.awaiting)
            backgroundScope.launch { model.observeWhileResumed() }
            tick(SceneTiming.SHAKE_UNCAP)
            assertTrue(state.awaiting)
            assertFalse(state.finished)
            model.advanceStep()
            assertTrue(state.finished)
            assertEquals(1, detector.peakListeners)
        }

    @Test
    fun diagnosticShakeDoesNotStartHardwareAndReopenGetsFreshInput() =
        runTest(dispatcher) {
            model.open(recipe, PlaybackProfile.WORKBENCH)
            model.selectStep(2)
            backgroundScope.launch { model.observeWhileResumed() }
            tick(SceneTiming.SHAKE_UNCAP)
            detector.emit()
            runCurrent()
            model.scrub(2_500)
            tick(5_000)
            assertEquals(0, detector.activeListeners)
            assertTrue(state.diagnostic)
            assertEquals(0, state.shake?.count)
            model.togglePause()
            tick(SceneTiming.SHAKE_UNCAP)
            assertEquals(1, detector.activeListeners)
            assertEquals(0, state.shake?.count)
        }

    private fun TestScope.tick(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }
}
