package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.device.ConnectivityStatus
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.usesWideLayout
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ErrorUiMapper
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.OfflineNotice
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.message
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout
import androidx.compose.ui.layout.Layout as ComposeLayout

internal data class ConstructorCallbacks(
    val openPicker: () -> Unit = {},
    val remove: (String) -> Unit = {},
    val clear: () -> Unit = {},
    val generate: () -> Unit = {},
    val retryGeneration: () -> Unit = {},
    val cancel: () -> Unit = {},
    val refreshIngredients: () -> Unit = {},
)

/** Показывает стойку и действия, доступные в текущем состоянии конструктора. */
@Composable
internal fun ConstructorScreen(
    state: ConstructorUiState,
    actions: ConstructorCallbacks,
    connectivity: ConnectivityStatus = ConnectivityStatus.UNKNOWN,
) {
    val scroll = rememberScrollState()
    if (usesWideLayout()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val sceneHeight = (maxHeight - Layout.space64).coerceAtLeast(Layout.space64)
            // Счётчик, три ряда ингредиентов, две кнопки и интервалы между ними.
            val wrappedSelectionHeight = Layout.space32 + Layout.touch * 3 + Layout.button * 2 + Layout.space4 * 3 + Layout.space8 * 2
            val scrollIngredients = state.atLimit && maxHeight < wrappedSelectionHeight
            Row(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = Layout.space24, vertical = Layout.space8),
                horizontalArrangement = Arrangement.spacedBy(Layout.space24),
            ) {
                ConstructorScene(state, Modifier.weight(0.45f), Modifier.heightIn(max = sceneHeight))
                ConstructorControls(
                    state,
                    actions,
                    Modifier.weight(0.55f),
                    wide = true,
                    scrollIngredients = scrollIngredients,
                    connectivity = connectivity,
                )
            }
        }
    } else if (state.atLimit) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val verticalPadding = Layout.space16
            FullPortraitConstructor(
                state,
                actions,
                maxHeight - verticalPadding * 2,
                connectivity = connectivity,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .padding(horizontal = Layout.space24, vertical = verticalPadding),
            )
        }
    } else {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(Layout.space24),
            verticalArrangement = Arrangement.spacedBy(Layout.space16),
        ) {
            ConstructorScene(state)
            ConstructorControls(state, actions, connectivity = connectivity)
        }
    }
}

@Composable
private fun FullPortraitConstructor(
    state: ConstructorUiState,
    actions: ConstructorCallbacks,
    viewportHeight: Dp,
    modifier: Modifier,
    connectivity: ConnectivityStatus,
) {
    ComposeLayout(
        modifier = modifier,
        content = {
            ConstructorTitle()
            BarScene(state.selected)
            ConstructorControls(state, actions, connectivity = connectivity)
        },
    ) { (title, scene, controls), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val heading = title.measure(loose)
        val panel = controls.measure(loose)
        val headingGap = Layout.space12.roundToPx()
        val panelGap = Layout.space16.roundToPx()
        val usedHeight = heading.height + headingGap + panelGap + panel.height
        val artHeight = (viewportHeight.roundToPx() - usedHeight).coerceAtLeast((Layout.space64 + Layout.space16).roundToPx())
        val bar = scene.measure(loose.copy(maxHeight = artHeight))

        layout(constraints.maxWidth, (usedHeight + bar.height).coerceAtLeast(constraints.minHeight)) {
            heading.placeRelative(0, 0)
            bar.placeRelative((constraints.maxWidth - bar.width) / 2, heading.height + headingGap)
            panel.placeRelative(0, heading.height + headingGap + bar.height + panelGap)
        }
    }
}

@Composable
private fun ConstructorScene(
    state: ConstructorUiState,
    modifier: Modifier = Modifier,
    sceneModifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Layout.space12)) {
        ConstructorTitle()
        BarScene(state.selected, sceneModifier)
    }
}

@Composable
private fun ConstructorTitle() {
    Text(stringResource(R.string.constructor_title), style = MaterialTheme.typography.headlineSmall)
}

@Composable
private fun ConstructorControls(
    state: ConstructorUiState,
    actions: ConstructorCallbacks,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    scrollIngredients: Boolean = false,
    connectivity: ConnectivityStatus = ConnectivityStatus.UNKNOWN,
) {
    val spacing =
        when {
            state.atLimit && wide -> Layout.space4
            state.atLimit -> Layout.space8
            else -> Layout.space12
        }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing)) {
        val selected = state.selected
        if (selected.isEmpty()) {
            Text(stringResource(R.string.bar_empty_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.bar_empty_hint))
        } else {
            Text(
                stringResource(R.string.bar_selection, selected.size, MAX_INGREDIENTS),
                style = MaterialTheme.typography.titleLarge,
            )
            SelectedIngredients(state, actions.remove, scrollIngredients)
        }
        OfflineNotice(connectivity)
        if (state.generationLocked) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(
                    Modifier.fillMaxWidth().padding(Layout.space12),
                    horizontalArrangement = Arrangement.spacedBy(Layout.space12),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(strokeWidth = Layout.focus)
                    Text(stringResource(state.generationWait.message(R.string.generating_recipe)))
                }
            }
            CocktailButton(stringResource(R.string.cancel_generation), actions.cancel, Modifier.fillMaxWidth(), kind = ButtonKind.Outline)
        } else {
            if (selected.size == 1) Message(R.string.minimum_ingredients)
            if (state.unavailableSelection.isNotEmpty()) Message(R.string.unavailable_ingredients)
            CocktailButton(stringResource(R.string.open_picker), actions.openPicker, Modifier.fillMaxWidth(), kind = ButtonKind.Outline)
            if (selected.isNotEmpty()) {
                CocktailButton(
                    stringResource(R.string.generate_recipe),
                    actions.generate,
                    Modifier.fillMaxWidth(),
                    enabled = state.canGenerate,
                )
                TextButton(onClick = actions.clear) { Text(stringResource(R.string.clear_bar)) }
            }
            if (state.sessionExpired) Message(R.string.recipe_session_expired)
            val failure = state.generation as? GenerationState.Failed
            if (failure != null) GenerationFailure(failure, state, actions)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedIngredients(
    state: ConstructorUiState,
    remove: (String) -> Unit,
    scrollHorizontally: Boolean,
) {
    val ingredients: @Composable () -> Unit = {
        state.selected.forEach { ingredient ->
            if (state.generationLocked) {
                Text(ingredient.name, Modifier.padding(Layout.space8))
            } else {
                TextButton(
                    onClick = { remove(ingredient.id) },
                    contentPadding = PaddingValues(horizontal = Layout.space4, vertical = Layout.space4),
                ) {
                    Text(ingredient.name)
                    Icon(
                        painterResource(R.drawable.ic_clear),
                        stringResource(R.string.remove_ingredient, ingredient.name),
                        Modifier.size(Layout.space16),
                    )
                }
            }
        }
    }
    val spacing = Arrangement.spacedBy(Layout.space4)
    if (scrollHorizontally) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = spacing) { ingredients() }
    } else {
        FlowRow(horizontalArrangement = spacing) { ingredients() }
    }
}

@Composable
private fun GenerationFailure(
    failure: GenerationState.Failed,
    state: ConstructorUiState,
    actions: ConstructorCallbacks,
) {
    val cause = failure.cause
    Message(
        generationErrorMessage(cause),
        important = cause == DomainError.ServiceUnavailable || cause is DomainError.ServiceUnavailableWithRetry,
    )
    if (failure.retrySeconds > 0) {
        Text(stringResource(R.string.retry_after, failure.retrySeconds))
    }
    if (cause.selectionNeedsRefresh()) {
        CocktailButton(stringResource(R.string.refresh_catalog), actions.refreshIngredients, Modifier.fillMaxWidth(), ButtonKind.Outline)
    } else if (state.canRetryGeneration) {
        CocktailButton(
            stringResource(R.string.retry),
            actions.retryGeneration,
            Modifier.fillMaxWidth(),
            ButtonKind.Outline,
            enabled = state.canGenerate,
        )
    }
}

@Composable
internal fun Message(
    @StringRes resource: Int,
    important: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.small,
        color = if (important) scheme.errorContainer else scheme.surfaceVariant,
        contentColor = if (important) scheme.onErrorContainer else scheme.onSurfaceVariant,
    ) {
        Text(stringResource(resource), Modifier.padding(Layout.space12), style = MaterialTheme.typography.bodyMedium)
    }
}

private fun DomainError.selectionNeedsRefresh(): Boolean =
    this is DomainError.Validation &&
        issues.any { it is InputValidationError.UnknownSelectedIngredient || it == InputValidationError.InvalidIngredientSelection }

@StringRes
private fun generationErrorMessage(error: DomainError): Int =
    when {
        error.selectionNeedsRefresh() -> R.string.unknown_selected_ingredient
        error is DomainError.Validation -> R.string.generation_invalid_selection
        else -> ErrorUiMapper.map(error, R.string.generation_error, R.string.generation_invalid_response).message
    }
