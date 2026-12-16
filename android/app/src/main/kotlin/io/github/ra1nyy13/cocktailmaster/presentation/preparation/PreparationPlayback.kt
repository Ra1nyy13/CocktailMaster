package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.ActionAnimator
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.IngredientVisualRegistry
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.SceneStateBuilder
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.SceneStep
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.SceneTiming
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.WorkbenchOverlay
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.WorkbenchScene
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.quantityLabel
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentStatus
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Отображает сцену, управление и полный план основного сценария и лаборатории. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PreparationPlayback(
    state: PreparationUiState,
    model: PreparationViewModel,
    registry: IngredientVisualRegistry,
    modifier: Modifier = Modifier,
    externalModal: Boolean = false,
    onTogglePause: () -> Unit = model::togglePause,
    header: @Composable (Boolean) -> Unit = {},
    extraControl: @Composable () -> Unit = {},
    footer: @Composable () -> Unit = {},
    stage: @Composable (SceneStep, PreparationUiState, Modifier) -> Unit = { scene, playback, placement ->
        PreparationStage(scene, playback, placement)
    },
) {
    var plan by rememberSaveable { mutableStateOf(false) }
    val builder = remember(state.recipe, state.steps, registry) { SceneStateBuilder(state.recipe.ingredients, state.steps, registry) }
    val scene = remember(builder, state.index) { builder.at(state.index) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 780.dp
        val compact = maxHeight < 485.dp
        val landscape = compact && maxWidth >= 520.dp

        fun showPlan(open: Boolean) {
            plan = open
            model.setModalPlan(externalModal || open && !wide)
        }

        fun select(index: Int) {
            model.selectStep(index)
            showPlan(false)
        }
        LaunchedEffect(model, plan, wide, externalModal) { model.setModalPlan(externalModal || plan && !wide) }
        BackHandler(enabled = plan, onBack = { showPlan(false) })
        Column(Modifier.fillMaxSize().padding(horizontal = Layout.space12, vertical = Layout.space8)) {
            header(landscape)
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Layout.space12)) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Layout.space8),
                ) {
                    if (state.invalid) {
                        ContentState(ContentStatus.Error, stringResource(R.string.preparation_invalid))
                    } else {
                        StageHeading(state, compact)
                        val playbackControls: @Composable () -> Unit = {
                            if (!state.finished) {
                                PlaybackControls(state, model, onTogglePause, { showPlan(!plan) }, extraControl)
                            }
                            footer()
                        }
                        if (landscape) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Layout.space12)) {
                                stage(scene, state, Modifier.width(228.dp))
                                Column(
                                    Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(Layout.space8),
                                ) { playbackControls() }
                            }
                        } else {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                stage(scene, state, Modifier.widthIn(max = 440.dp).fillMaxWidth())
                            }
                            playbackControls()
                        }
                    }
                }
                if (wide && plan) FullPlan(state, ::select, Modifier.width(265.dp))
            }
        }
        if (!wide && plan) {
            ModalBottomSheet(onDismissRequest = { showPlan(false) }) {
                FullPlan(state, ::select, Modifier.heightIn(max = 440.dp))
            }
        }
    }
}

/** Отрисовывает сцену текущего шага вместе со сборкой и открытием шейкера. */
@Composable
internal fun PreparationStage(
    scene: SceneStep,
    state: PreparationUiState,
    modifier: Modifier = Modifier,
    overlay: WorkbenchOverlay? = null,
) {
    val shake = state.shake
    val assembly = ActionAnimator.fraction(state.elapsedMillis, SceneTiming.SHAKE_UNCAP)
    val closure =
        when {
            shake == null -> 0f
            shake.phase == ShakePhase.Complete -> 1f - assembly
            state.shakerClosed -> 1f
            else -> assembly
        }
    WorkbenchScene(scene, state.elapsedMillis, modifier, closure, (shake?.count ?: 0).toFloat() / REQUIRED_SHAKES, overlay)
}

@Composable
private fun StageHeading(
    state: PreparationUiState,
    compact: Boolean,
) {
    if (state.finished) {
        Text(stringResource(R.string.result_title), style = MaterialTheme.typography.headlineSmall)
        return
    }
    val amount = state.ingredient?.let { quantityLabel(it.quantity) }
    val title = stepTitle(state.step, state.ingredient?.name)
    if (compact) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Layout.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.preparation_step, state.index + 1, state.steps.size), style = MaterialTheme.typography.labelSmall)
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (amount != null) Text(amount, style = MaterialTheme.typography.titleMedium)
        }
    } else {
        Text(stringResource(R.string.preparation_step, state.index + 1, state.steps.size), style = MaterialTheme.typography.labelMedium)
        Text(title, style = MaterialTheme.typography.headlineSmall)
        if (amount != null) Text(amount, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun PlaybackControls(
    state: PreparationUiState,
    model: PreparationViewModel,
    togglePause: () -> Unit,
    togglePlan: () -> Unit,
    extraControl: @Composable () -> Unit,
) {
    val shake = state.shake
    if (shake != null && (state.shakerClosed || shake.phase == ShakePhase.Complete)) {
        ShakeStage(shake, model::shakeOnScreen, model::skipShake, Modifier.fillMaxWidth(), state.canUseShake)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Layout.space8)) {
        FilterChip(state.mode == PlaybackMode.AUTOMATIC, {
            model.setMode(PlaybackMode.AUTOMATIC)
        }, { Text(stringResource(R.string.preparation_auto)) })
        FilterChip(
            state.mode == PlaybackMode.MANUAL,
            { model.setMode(PlaybackMode.MANUAL) },
            { Text(stringResource(R.string.preparation_manual)) },
        )
    }
    Row(Modifier.fillMaxWidth()) {
        PlaybackButton(R.string.preparation_previous, model::previousStep, Modifier.weight(1f), enabled = state.index > 0)
        PlaybackButton(
            if (state.paused) R.string.preparation_continue else R.string.preparation_pause,
            togglePause,
            Modifier.weight(1f),
            enabled = !state.awaiting || state.paused,
        )
        val last = state.index == state.steps.lastIndex
        PlaybackButton(
            if (last && state.awaiting) R.string.preparation_skip_confirm else R.string.preparation_next,
            model::advanceStep,
            Modifier.weight(1f),
            enabled = !last || state.awaiting,
        )
    }
    Row(Modifier.fillMaxWidth()) {
        PlaybackButton(R.string.preparation_repeat_step, model::replayStep, Modifier.weight(1f))
        PlaybackButton(R.string.preparation_plan, togglePlan, Modifier.weight(1f))
        extraControl()
    }
}

/** Кнопка действий воспроизведения для узких и широких компоновок. */
@Composable
internal fun PlaybackButton(
    @StringRes label: Int,
    click: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    TextButton(onClick = click, modifier = modifier, enabled = enabled, contentPadding = PaddingValues(horizontal = Layout.space4)) {
        Text(stringResource(label), textAlign = TextAlign.Center)
    }
}

@Composable
private fun FullPlan(
    state: PreparationUiState,
    select: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(Layout.space12).testTag("preparation-plan")) {
        Text(stringResource(R.string.preparation_plan), style = MaterialTheme.typography.titleMedium)
        LazyColumn {
            itemsIndexed(state.steps) { index, step ->
                val rowId = (step as? PreparationStep.IngredientStep)?.recipeIngredientId
                val name =
                    state.recipe.ingredients
                        .firstOrNull { it.id.equals(rowId, ignoreCase = true) }
                        ?.name
                val title = stepTitle(step, name)
                FilterChip(
                    selected = index == state.index,
                    onClick = { select(index) },
                    label = { Text(stringResource(R.string.preparation_plan_item, index + 1, title)) },
                    modifier = Modifier.fillMaxWidth().testTag("preparation-step-$index"),
                )
            }
        }
    }
}

@Composable
private fun stepTitle(
    step: PreparationStep?,
    name: String?,
): String {
    val title =
        when (step) {
            is PreparationStep.IngredientStep ->
                when (step.action) {
                    IngredientAction.ADD -> R.string.preparation_add
                    IngredientAction.MUDDLE -> R.string.preparation_muddle
                    IngredientAction.SLICE -> R.string.preparation_slice
                    IngredientAction.SQUEEZE -> R.string.preparation_squeeze
                }
            is PreparationStep.MixingStep -> if (step.method == MixingMethod.SHAKE) R.string.shake_title else R.string.preparation_stir
            null -> R.string.result_title
        }
    return if (name == null) stringResource(title) else stringResource(title, name)
}
