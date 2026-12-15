package io.github.ra1nyy13.cocktailmaster.presentation.lab

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PlaybackButton
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationPlayback
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationStage
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.ActionAnimator
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.WorkbenchOverlay
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.WorkbenchScene
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.offset
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.withAssetTransform
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

private enum class Panel { CONFIGURE, GALLERY }

/** Запускает рабочую сцену с отладочными рецептами и инструментами просмотра кадров. */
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
    var previewMillis by rememberSaveable { mutableLongStateOf(-1L) }
    var previewRun by rememberSaveable { mutableIntStateOf(-1) }
    var preset by rememberSaveable { mutableStateOf(initial.preset) }
    var action by rememberSaveable { mutableStateOf(initial.action) }
    var ingredient by rememberSaveable { mutableStateOf(initial.ingredient) }
    var measure by rememberSaveable { mutableStateOf(initial.measure) }
    val options = LabOptions(preset, action, ingredient, measure)

    fun preview(
        run: Int,
        elapsed: Long,
    ) {
        model.pause()
        previewRun = run
        previewMillis = elapsed
    }

    LaunchedEffect(model) {
        if (model.uiState.value == null) {
            model.open(labRecipe(options))
            if (step >= 0) model.selectStep(step)
            if (frame >= 0) model.uiState.value?.let { preview(it.run, frame.toLong()) }
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { model.observeWhileResumed() }
    }

    val current = state ?: return
    val showingFrame = diagnostic && previewRun == current.run && previewMillis >= 0
    val displayed = if (showingFrame) current.copy(elapsedMillis = previewMillis.coerceIn(0L, current.actionDuration)) else current

    fun showPanel(next: Panel?) {
        panel = next
        if (next != null) model.setModalPlan(true)
    }

    fun applyOptions() {
        showPanel(null)
        model.restart(labRecipe(options))
        if (preset == LabPreset.DEMO) model.selectStep(if (action == LabAction.STIR || action == LabAction.SHAKE) 2 else 0)
    }

    Surface(color = MaterialTheme.colorScheme.background) {
        PreparationPlayback(
            displayed,
            model,
            labRegistry,
            Modifier.safeDrawingPadding(),
            externalModal = panel != null,
            onTogglePause = {
                previewMillis = -1L
                model.togglePause()
            },
            header = { landscape ->
                LabHeader(landscape, dark, changeTheme, { showPanel(Panel.CONFIGURE) }, { showPanel(Panel.GALLERY) })
            },
            extraControl = {
                PlaybackButton(
                    R.string.lab_diagnostic,
                    {
                        diagnostic = !diagnostic
                        if (!diagnostic) previewMillis = -1L
                    },
                )
            },
            footer = {
                if (displayed.finished) {
                    CocktailButton(stringResource(R.string.result_repeat), { model.restart(displayed.recipe) }, Modifier.fillMaxWidth())
                } else if (diagnostic) {
                    FilterChip(geometry, { geometry = !geometry }, { Text(stringResource(R.string.lab_geometry)) })
                    Text(stringResource(R.string.lab_frame, displayed.elapsedMillis))
                    Slider(
                        value = displayed.elapsedMillis.coerceIn(0L, displayed.actionDuration).toFloat(),
                        onValueChange = { preview(displayed.run, it.toLong()) },
                        valueRange = 0f..displayed.actionDuration.toFloat(),
                        modifier = Modifier.testTag("lab-frame"),
                    )
                }
            },
            stage = { scene, playback, placement ->
                val overlay = if (diagnostic && geometry) geometryOverlay else null
                if (showingFrame && playback.shake != null) {
                    val phase = ActionAnimator.fraction(playback.elapsedMillis, playback.actionDuration)
                    val closure = if (phase < 0.5f) (phase * 3f).coerceAtMost(1f) else ((1f - phase) * 4f).coerceAtMost(1f)
                    WorkbenchScene(scene, playback.elapsedMillis, placement, closure, phase, overlay)
                } else {
                    PreparationStage(scene, playback, placement, overlay)
                }
            },
        )
    }

    val activePanel = panel
    if (activePanel != null) {
        ModalBottomSheet(onDismissRequest = { showPanel(null) }) {
            when (activePanel) {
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

@Composable
private fun LabHeader(
    landscape: Boolean,
    dark: Boolean,
    changeTheme: () -> Unit,
    configure: () -> Unit,
    gallery: () -> Unit,
) {
    val actions: @Composable () -> Unit = {
        TextButton(onClick = configure) { Text(stringResource(R.string.lab_configure)) }
        TextButton(onClick = gallery) { Text(stringResource(R.string.lab_gallery)) }
    }
    val theme: @Composable () -> Unit = {
        TextButton(onClick = changeTheme) { Text(stringResource(if (dark) R.string.lab_light else R.string.lab_dark)) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.lab_title), style = MaterialTheme.typography.titleLarge)
        if (landscape) {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                actions()
                theme()
            }
        } else {
            theme()
        }
    }
    if (!landscape) Row(Modifier.horizontalScroll(rememberScrollState())) { actions() }
}

private val geometryOverlay: WorkbenchOverlay = { art, pose, masks, points ->
    val guide = Color(0xFF72DAD1)
    withAssetTransform(pose) {
        masks.forEach { drawPath(art.path(it), guide.copy(alpha = 0.75f), style = Stroke(2.4f)) }
    }
    points.forEach {
        drawCircle(guide, 2.2f, it.offset())
        drawCircle(Color(0xFF1E3231), 2.2f, it.offset(), style = Stroke(0.7f))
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
