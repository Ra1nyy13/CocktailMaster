package io.github.ra1nyy13.cocktailmaster.presentation.lab

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.MixingMethod
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PlaybackMode
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PlaybackProfile
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationUiState
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.REQUIRED_SHAKES
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.ShakePhase
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.ShakeStage
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.ActionAnimator
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.SceneStateBuilder
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.SceneTiming
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.WorkbenchScene
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.quantityLabel
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

private enum class Panel { PLAN, CONFIGURE, GALLERY }

/** Показывает изолированный прототип с теми же сценой и владельцем воспроизведения для всех примеров. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PreparationLab(
    model: PreparationViewModel,
    initial: LabOptions = LabOptions(),
    step: Int = -1,
    frame: Int = -1,
    dark: Boolean = true,
    initialGeometry: Boolean = false,
    changeTheme: () -> Unit = {},
) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var panel by rememberSaveable { mutableStateOf<Panel?>(null) }
    var diagnostic by rememberSaveable { mutableStateOf(frame >= 0) }
    var geometry by rememberSaveable { mutableStateOf(initialGeometry) }
    var preset by rememberSaveable { mutableStateOf(initial.preset) }
    var action by rememberSaveable { mutableStateOf(initial.action) }
    var ingredient by rememberSaveable { mutableStateOf(initial.ingredient) }
    var measure by rememberSaveable { mutableStateOf(initial.measure) }
    val options = LabOptions(preset, action, ingredient, measure)

    LaunchedEffect(model) {
        if (model.uiState.value == null) {
            model.open(labRecipe(options), PlaybackProfile.WORKBENCH)
            if (step >= 0) model.selectStep(step)
            if (frame >= 0) model.scrub(frame.toLong())
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { model.observeWhileResumed() }
    }

    Surface(color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val wide = maxWidth >= 780.dp
            val compact = maxHeight < 485.dp
            val sideBySide = compact && maxWidth >= 520.dp

            fun updatePanel(next: Panel?) {
                panel = next
                model.setModalPlan(next != null && !(next == Panel.PLAN && wide))
            }
            LaunchedEffect(panel, wide) { model.setModalPlan(panel != null && !(panel == Panel.PLAN && wide)) }
            val current = state ?: return@BoxWithConstraints

            fun applyOptions() {
                updatePanel(null)
                model.restart(labRecipe(options), PlaybackProfile.WORKBENCH)
                if (preset == LabPreset.DEMO) {
                    model.selectStep(if (action == LabAction.STIR || action == LabAction.SHAKE) 2 else 0)
                }
            }

            Row(Modifier.fillMaxSize().padding(horizontal = Layout.space12), horizontalArrangement = Arrangement.spacedBy(Layout.space12)) {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = Layout.space8),
                    verticalArrangement = Arrangement.spacedBy(Layout.space8),
                ) {
                    if (sideBySide) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.lab_title), style = MaterialTheme.typography.titleLarge)
                            Row(Modifier.horizontalScroll(rememberScrollState())) {
                                LabScenarioActions({ updatePanel(Panel.CONFIGURE) }, { updatePanel(Panel.GALLERY) })
                                ThemeAction(dark, changeTheme)
                            }
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.lab_title), style = MaterialTheme.typography.titleLarge)
                            ThemeAction(dark, changeTheme)
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            LabScenarioActions({ updatePanel(Panel.CONFIGURE) }, { updatePanel(Panel.GALLERY) })
                        }
                    }

                    if (current.invalid) {
                        Text(stringResource(R.string.preparation_invalid))
                    } else {
                        LabPlayback(
                            current,
                            compact,
                            sideBySide,
                            model,
                            diagnostic,
                            geometry,
                            toggleDiagnostic = { diagnostic = !diagnostic },
                            toggleGeometry = { geometry = !geometry },
                            togglePlan = { updatePanel(if (panel == Panel.PLAN) null else Panel.PLAN) },
                        )
                    }
                }
                if (wide && panel == Panel.PLAN) {
                    PlanPanel(current, {
                        model.selectStep(it)
                        updatePanel(null)
                    }, Modifier.width(265.dp))
                }
            }

            val activePanel = panel
            if (activePanel != null && !(wide && activePanel == Panel.PLAN)) {
                ModalBottomSheet(onDismissRequest = { updatePanel(null) }) {
                    when (activePanel) {
                        Panel.PLAN ->
                            PlanPanel(current, {
                                model.selectStep(it)
                                updatePanel(null)
                            }, Modifier.heightIn(max = 440.dp))
                        Panel.CONFIGURE ->
                            Column(
                                Modifier.verticalScroll(rememberScrollState()).padding(Layout.space16),
                                verticalArrangement = Arrangement.spacedBy(Layout.space8),
                            ) {
                                Menu(LabPreset.entries, preset, { stringResource(it.label) }) { preset = it }
                                if (preset == LabPreset.DEMO) {
                                    Menu(LabAction.entries, action, { stringResource(it.label) }) { action = it }
                                    Menu(LabIngredient.entries, ingredient, { it.title }) { ingredient = it }
                                    Menu(LabMeasure.entries, measure, { stringResource(it.label) }) { measure = it }
                                }
                                CocktailButton(stringResource(R.string.lab_apply), ::applyOptions, Modifier.fillMaxWidth())
                            }
                        Panel.GALLERY -> Gallery()
                    }
                }
            }
        }
    }
}

@Composable
private fun LabScenarioActions(
    configure: () -> Unit,
    gallery: () -> Unit,
) {
    TextButton(onClick = configure) { Text(stringResource(R.string.lab_configure)) }
    TextButton(onClick = gallery) { Text(stringResource(R.string.lab_gallery)) }
}

@Composable
private fun ThemeAction(
    dark: Boolean,
    changeTheme: () -> Unit,
) {
    TextButton(onClick = changeTheme) { Text(stringResource(if (dark) R.string.lab_light else R.string.lab_dark)) }
}

@Composable
private fun LabPlayback(
    state: PreparationUiState,
    compact: Boolean,
    sideBySide: Boolean,
    model: PreparationViewModel,
    diagnostic: Boolean,
    geometry: Boolean,
    toggleDiagnostic: () -> Unit,
    toggleGeometry: () -> Unit,
    togglePlan: () -> Unit,
) {
    val builder = remember(state.recipe, state.steps) { SceneStateBuilder(state.recipe.ingredients, state.steps, labRegistry) }
    val scene = remember(builder, state.index) { builder.at(state.index) }
    val shake = state.shake
    val phase = ActionAnimator.fraction(state.elapsedMillis, state.actionDuration)
    val cap =
        when {
            shake == null -> 0f
            state.diagnostic -> if (phase < 0.5f) (phase * 3f).coerceAtMost(1f) else ((1f - phase) * 4f).coerceAtMost(1f)
            shake.phase == ShakePhase.Complete -> 1f - ActionAnimator.fraction(state.elapsedMillis, SceneTiming.SHAKE_UNCAP)
            state.shakerClosed -> 1f
            else -> ActionAnimator.fraction(state.elapsedMillis, SceneTiming.SHAKE_UNCAP)
        }
    val shakeProgress =
        if (state.diagnostic && shake != null) phase else (shake?.count ?: 0).toFloat() / REQUIRED_SHAKES
    val stage: @Composable (Modifier) -> Unit = { stageModifier ->
        WorkbenchScene(
            scene,
            state.elapsedMillis,
            stageModifier,
            cap,
            shakeProgress,
            showGeometry = diagnostic && geometry,
        )
    }
    val controls: @Composable () -> Unit = {
        LabPlaybackControls(state, model, diagnostic, geometry, toggleDiagnostic, toggleGeometry, togglePlan)
    }
    if (sideBySide) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Layout.space12)) {
            stage(Modifier.width(242.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Layout.space8)) {
                LabStageHeading(state, compact = true)
                controls()
            }
        }
    } else {
        LabStageHeading(state, compact)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            stage(Modifier.widthIn(max = if (compact) 300.dp else 540.dp).fillMaxWidth())
        }
        controls()
    }
}

@Composable
private fun LabStageHeading(
    state: PreparationUiState,
    compact: Boolean,
) {
    if (state.finished) {
        Text(stringResource(R.string.result_title), style = MaterialTheme.typography.headlineSmall)
    } else {
        Text(stringResource(R.string.preparation_step, state.index + 1, state.steps.size), style = MaterialTheme.typography.labelMedium)
        val title = stepTitle(state.step, state.ingredient?.name)
        val amount = state.ingredient?.let { quantityLabel(it.quantity) }
        if (compact) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Layout.space12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                if (amount != null) Text(amount, style = MaterialTheme.typography.titleLarge)
            }
        } else {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            if (amount != null) Text(amount, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun LabPlaybackControls(
    state: PreparationUiState,
    model: PreparationViewModel,
    diagnostic: Boolean,
    geometry: Boolean,
    toggleDiagnostic: () -> Unit,
    toggleGeometry: () -> Unit,
    togglePlan: () -> Unit,
) {
    val shake = state.shake
    if (shake != null && !state.diagnostic && (state.shakerClosed || shake.phase == ShakePhase.Complete)) {
        ShakeStage(
            state.recipe.name,
            shake,
            model::shakeOnScreen,
            model::skipShake,
            showIllustration = false,
            controlsEnabled = state.canUseShake,
        )
    }

    if (state.finished) {
        CocktailButton(stringResource(R.string.result_repeat), { model.restart(state.recipe) }, Modifier.fillMaxWidth())
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Layout.space8)) {
            FilterChip(
                state.mode == PlaybackMode.AUTOMATIC,
                { model.setMode(PlaybackMode.AUTOMATIC) },
                { Text(stringResource(R.string.lab_auto)) },
            )
            FilterChip(
                state.mode == PlaybackMode.MANUAL,
                { model.setMode(PlaybackMode.MANUAL) },
                { Text(stringResource(R.string.lab_manual)) },
            )
        }
        Row(Modifier.fillMaxWidth()) {
            LabControl(R.string.lab_previous, { model.selectStep(state.index - 1) }, Modifier.weight(1f), enabled = state.index > 0)
            LabControl(
                if (state.paused) R.string.lab_continue else R.string.lab_pause,
                model::togglePause,
                Modifier.weight(1f),
                enabled = !state.awaiting || state.diagnostic,
            )
            val last = state.index == state.steps.lastIndex
            LabControl(
                if (last) R.string.preparation_skip_confirm else R.string.lab_next,
                model::advanceStep,
                Modifier.weight(1f),
                enabled = !last || state.awaiting,
            )
        }
        Row(Modifier.fillMaxWidth()) {
            LabControl(R.string.lab_repeat_action, model::replayStep, Modifier.weight(1f))
            LabControl(R.string.lab_plan, togglePlan, Modifier.weight(1f))
            LabControl(R.string.lab_diagnostic, toggleDiagnostic, Modifier.weight(1f))
        }
        if (diagnostic) {
            FilterChip(geometry, toggleGeometry, { Text(stringResource(R.string.lab_geometry)) })
            Text(stringResource(R.string.lab_frame, state.elapsedMillis))
            Slider(
                value = state.elapsedMillis.coerceIn(0L, state.actionDuration).toFloat(),
                onValueChange = { model.scrub(it.toLong()) },
                valueRange = 0f..state.actionDuration.toFloat(),
                modifier = Modifier.testTag("lab-frame"),
            )
        }
    }
}

@Composable
private fun LabControl(
    @StringRes label: Int,
    click: () -> Unit,
    modifier: Modifier,
    enabled: Boolean = true,
) {
    TextButton(onClick = click, modifier = modifier, enabled = enabled, contentPadding = PaddingValues(horizontal = Layout.space4)) {
        Text(stringResource(label), textAlign = TextAlign.Center)
    }
}

@Composable
private fun PlanPanel(
    state: PreparationUiState,
    select: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(Layout.space12).testTag("lab-plan")) {
        Text(stringResource(R.string.lab_plan), style = MaterialTheme.typography.titleMedium)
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
                    label = { Text(stringResource(R.string.lab_plan_item, index + 1, title)) },
                    modifier = Modifier.fillMaxWidth().testTag("lab-step-$index"),
                )
            }
        }
    }
}

@Composable
private fun Gallery() {
    LazyColumn(Modifier.heightIn(max = 480.dp).padding(Layout.space16).testTag("lab-gallery")) {
        itemsIndexed(LabIngredient.entries) { index, item ->
            val visual = labRegistry.resolve(item.row(index, LabMeasure.ML.quantity))
            Row(Modifier.fillMaxWidth().padding(Layout.space8), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(visual.art.drawable), null, Modifier.size(48.dp))
                Text(
                    stringResource(R.string.lab_gallery_item, item.title, visual.form.name),
                    Modifier.padding(start = Layout.space12),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun <T> Menu(
    choices: List<T>,
    selection: T,
    label: @Composable (T) -> String,
    select: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        TextButton(onClick = { expanded = true }) { Text(label(selection)) }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            choices.forEach {
                DropdownMenuItem(
                    text = { Text(label(it)) },
                    onClick = {
                        expanded = false
                        select(it)
                    },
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
    @StringRes val title =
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
