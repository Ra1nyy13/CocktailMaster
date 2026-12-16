package io.github.ra1nyy13.cocktailmaster.presentation.lab

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ra1nyy13.cocktailmaster.domain.device.ShakeObservationFailure
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.BuildPreparationSequenceUseCase
import io.github.ra1nyy13.cocktailmaster.domain.usecase.preparation.ObserveShakingUseCase
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.ElapsedClock
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.FakeShakeDetector
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PlaybackMode
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.ShakePhase
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.SceneTiming
import io.github.ra1nyy13.cocktailmaster.presentation.testing.ConstructorTestActivity
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.CocktailMasterTheme
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicLong

@RunWith(AndroidJUnit4::class)
internal class PreparationLabTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val clock = AtomicLong()
    private val detector = FakeShakeDetector()
    private val model =
        PreparationViewModel(BuildPreparationSequenceUseCase(), ObserveShakingUseCase(detector), ElapsedClock(clock::get))
    private val state get() = checkNotNull(model.uiState.value)
    private lateinit var activity: ActivityScenario<ConstructorTestActivity>
    private var dark by mutableStateOf(true)

    @Volatile
    private var width = 0

    @Volatile
    private var orientation = Configuration.ORIENTATION_UNDEFINED

    @After
    fun close() {
        if (::activity.isInitialized) activity.close()
        ConstructorTestActivity.testContent = null
        model.viewModelScope.cancel()
    }

    @Test
    fun manualAdvanceAndReplayKeepIngredientFocusAndTiming() {
        start()
        val ids = state.recipe.ingredients.map { it.id }
        focus(ids[0])
        compose.onNodeWithText("Пошагово").performScrollTo().assertIsSelected()
        elapse(SceneTiming.TOTAL)
        compose.waitUntil(5_000) { state.awaiting }
        focus(ids[0])
        assertEquals(PlaybackMode.MANUAL, state.mode)
        compose.onNodeWithText("Следующий").performScrollTo().performClick()
        focus(ids[1])
        val run = state.run
        compose.onNodeWithText("Повторить шаг").performScrollTo().performClick()
        assertTrue(state.run > run)
        assertEquals(0L, state.elapsedMillis)
        compose.onNodeWithText("Предыдущий").performScrollTo().performClick()
        focus(ids[0])
        compose.onNodeWithTag("workbench").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun openingPlanUsesWindowWidthAndSelectingAStepEntersManualMode() {
        start(LabOptions(preset = LabPreset.EIGHT))
        compose.onNodeWithText("Полный план").performScrollTo().performClick()
        compose.onNodeWithTag("preparation-plan").assertIsDisplayed()
        compose.waitUntil(5_000) { state.modalPlan == (width < 780) }
        compose.onNodeWithTag("preparation-step-2").performScrollTo().performClick()
        assertEquals(PlaybackMode.MANUAL, state.mode)
        assertEquals(2, state.index)
        focus(state.recipe.ingredients[2].id)
        compose.onNodeWithTag("preparation-plan").assertDoesNotExist()
    }

    @Test
    fun diagnosticFrameSurvivesRotationAndThemeChange() {
        start(LabOptions(preset = LabPreset.EIGHT), frame = 0)
        compose.onNodeWithTag("lab-frame").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(2_710f) }
        compose.onNodeWithText("Кадр 2710 мс").assertExists()
        activity.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        compose.waitUntil(10_000) { orientation == Configuration.ORIENTATION_LANDSCAPE }
        val lastIngredient = compose.onNodeWithTag("shelf-${state.recipe.ingredients.last().id}").assertIsDisplayed()
        val sceneWidth =
            with(compose.density) {
                compose
                    .onNodeWithTag("workbench")
                    .fetchSemanticsNode()
                    .size.width
                    .toDp()
            }
        if (sceneWidth < 260.dp) {
            val layouts = mutableListOf<TextLayoutResult>()
            lastIngredient.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(1, layouts.single().lineCount)
        }
        compose.onNodeWithText("Светлая тема").assertIsDisplayed().performClick()
        compose.onNodeWithTag("lab-frame").performScrollTo().assertIsDisplayed()
        assertTrue(state.paused)
        compose.onNodeWithText("Кадр 2710 мс").assertExists()
        assertEquals(0, state.index)
    }

    @Test
    fun directTransferRetainsSourceUntilTheLastFrameAndScrubsBack() {
        start(LabOptions(preset = LabPreset.DEMO, ingredient = LabIngredient.MINT, measure = LabMeasure.PCS), frame = 3_540)
        val source = compose.onNodeWithTag("shelf-${state.recipe.ingredients.first().id}")
        val slider = compose.onNodeWithTag("lab-frame")
        val active = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Текущий ингредиент")
        val added = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Порция добавлена")
        source.assert(active)
        slider.performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(SceneTiming.TOTAL.toFloat()) }
        source.assert(added)
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(SceneTiming.READ.toFloat()) }
        source.assert(active)
        assertEquals(0, state.index)
    }

    @Test
    fun longCounterKeepsAllTwelveRowsInTheSameScene() {
        start(LabOptions(preset = LabPreset.LONG), frame = 0)
        assertEquals(12, state.recipe.ingredients.size)
        compose.onNodeWithTag("workbench").assertIsDisplayed()
        compose.onNodeWithTag("shelf-${state.recipe.ingredients.last().id}").performScrollTo().assertIsDisplayed()
        focus(
            state.recipe.ingredients
                .first()
                .id,
        )
    }

    @Test
    fun sensorFollowsLifecycleAndModalPlanThenUsesScreenAlternative() {
        start(LabOptions(preset = LabPreset.DEMO, action = LabAction.SHAKE), step = 2)
        elapse(SceneTiming.SHAKE_UNCAP)
        compose.waitUntil(5_000) { detector.activeListeners == 1 }
        detector.emit()
        compose.waitUntil(5_000) { state.shake?.count == 1 }
        activity.moveToState(Lifecycle.State.CREATED)
        compose.waitUntil(5_000) { detector.activeListeners == 0 }
        detector.emit()
        activity.moveToState(Lifecycle.State.RESUMED)
        compose.waitUntil(5_000) { detector.activeListeners == 1 }
        if (width < 780) {
            compose.onNodeWithText("Полный план").performScrollTo().performClick()
            compose.waitUntil(5_000) { detector.activeListeners == 0 }
            compose.onNodeWithTag("preparation-step-2").performScrollTo().performClick()
            elapse(SceneTiming.SHAKE_UNCAP)
            compose.waitUntil(5_000) { detector.activeListeners == 1 }
        }
        compose.onNodeWithText("Встряхнуть на экране").performScrollTo().performClick()
        compose.waitUntil(5_000) { detector.activeListeners == 0 }
        compose.onNodeWithText("Встряхиваем…").performScrollTo().assertIsNotEnabled()
        activity.moveToState(Lifecycle.State.CREATED)
        elapse(3_000)
        compose.waitUntil(5_000) { state.shake?.phase == ShakePhase.Complete }
        assertEquals(2, state.index)
        activity.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        elapse(SceneTiming.SHAKE_UNCAP)
        compose.waitUntil(5_000) { state.awaiting }
        compose.onNodeWithText("К результату").performScrollTo().performClick()
        compose.onNodeWithText("Коктейль готов").performScrollTo().assertIsDisplayed()
        assertEquals(1, detector.peakListeners)
    }

    @Test
    fun missingSensorAndUnknownModelStayUsable() {
        detector.failure = ShakeObservationFailure.SensorUnavailable
        start(LabOptions(preset = LabPreset.DEMO, action = LabAction.SHAKE, ingredient = LabIngredient.UNKNOWN), step = 2)
        elapse(SceneTiming.SHAKE_UNCAP)
        compose.waitUntil(5_000) { state.shake?.sensorFailure != null }
        compose.onNodeWithText("Датчик движения недоступен. Используйте экранную кнопку.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Графические модели").performScrollTo().performClick()
        compose.onNodeWithTag("lab-gallery").assertIsDisplayed()
    }

    private fun start(
        initial: LabOptions = LabOptions(),
        step: Int = -1,
        frame: Int = -1,
    ) {
        ConstructorTestActivity.testContent = {
            val configuration = LocalConfiguration.current
            val windowWidth =
                with(LocalDensity.current) {
                    LocalWindowInfo.current.containerSize.width
                        .toDp()
                        .value
                        .toInt()
                }
            SideEffect {
                width = windowWidth
                orientation = configuration.orientation
            }
            CocktailMasterTheme(dark, dynamicColor = false) {
                PreparationLab(model, initial, step, frame, dark) { dark = !dark }
            }
        }
        activity = ActivityScenario.launch(ConstructorTestActivity::class.java)
        activity.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        compose.waitUntil(10_000) { model.uiState.value != null && orientation == Configuration.ORIENTATION_PORTRAIT }
        compose.waitForIdle()
    }

    private fun focus(id: String) {
        compose.onNodeWithTag("shelf-$id").assertIsSelected()
    }

    private fun elapse(millis: Long) {
        compose.waitForIdle()
        clock.addAndGet(millis)
    }
}
