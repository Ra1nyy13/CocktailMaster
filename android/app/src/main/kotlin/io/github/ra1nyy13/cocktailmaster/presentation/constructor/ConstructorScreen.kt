package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import androidx.annotation.StringRes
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
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.error.DomainError
import io.github.ra1nyy13.cocktailmaster.domain.validation.InputValidationError
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.usesWideLayout
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

internal data class ConstructorCallbacks(
    val openPicker: () -> Unit = {},
    val remove: (String) -> Unit = {},
    val clear: () -> Unit = {},
    val generate: () -> Unit = {},
    val cancel: () -> Unit = {},
    val refreshIngredients: () -> Unit = {},
)

/** Показывает стойку и действия, доступные в текущем состоянии конструктора. */
@Composable
internal fun ConstructorScreen(
    state: ConstructorUiState,
    actions: ConstructorCallbacks,
) {
    val scroll = rememberScrollState()
    if (usesWideLayout()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val sceneHeight = (maxHeight - Layout.space64).coerceAtLeast(Layout.space64)
            Row(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = Layout.space24, vertical = Layout.space8),
                horizontalArrangement = Arrangement.spacedBy(Layout.space24),
            ) {
                ConstructorScene(state, Modifier.weight(0.45f), Modifier.heightIn(max = sceneHeight))
                ConstructorControls(state, actions, Modifier.weight(0.55f), wide = true)
            }
        }
    } else {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(Layout.space24),
            verticalArrangement = Arrangement.spacedBy(Layout.space16),
        ) {
            ConstructorScene(state)
            ConstructorControls(state, actions)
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
        Text(stringResource(R.string.constructor_title), style = MaterialTheme.typography.headlineSmall)
        BarScene(state.selected, sceneModifier)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConstructorControls(
    state: ConstructorUiState,
    actions: ConstructorCallbacks,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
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
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Layout.space4)) {
                selected.forEach { ingredient ->
                    if (state.generationLocked) {
                        Text(ingredient.name, Modifier.padding(Layout.space8))
                    } else {
                        TextButton(
                            onClick = { actions.remove(ingredient.id) },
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
        }
        if (state.generationLocked) {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(
                    Modifier.fillMaxWidth().padding(Layout.space12),
                    horizontalArrangement = Arrangement.spacedBy(Layout.space12),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(strokeWidth = Layout.focus)
                    Text(stringResource(R.string.generating_recipe))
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
            if (failure != null) GenerationFailure(failure, state.canGenerate, actions)
        }
    }
}

@Composable
private fun GenerationFailure(
    failure: GenerationState.Failed,
    canGenerate: Boolean,
    actions: ConstructorCallbacks,
) {
    val cause = failure.cause
    Message(
        errorMessage(cause),
        important = cause == DomainError.ServiceUnavailable || cause is DomainError.ServiceUnavailableWithRetry,
    )
    if (failure.retrySeconds > 0) {
        Text(stringResource(R.string.retry_after, failure.retrySeconds))
    }
    if (cause.selectionNeedsRefresh()) {
        CocktailButton(stringResource(R.string.refresh_catalog), actions.refreshIngredients, Modifier.fillMaxWidth(), ButtonKind.Outline)
    } else {
        CocktailButton(stringResource(R.string.retry), actions.generate, Modifier.fillMaxWidth(), ButtonKind.Outline, enabled = canGenerate)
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
internal fun errorMessage(
    error: DomainError,
    catalog: Boolean = false,
): Int =
    when (error) {
        DomainError.NetworkUnavailable -> R.string.constructor_offline
        DomainError.Timeout -> R.string.constructor_timeout
        DomainError.ServiceUnavailable, is DomainError.ServiceUnavailableWithRetry -> R.string.constructor_unavailable
        is DomainError.RateLimited -> R.string.constructor_rate_limited
        DomainError.InvalidResponse -> if (catalog) R.string.catalog_invalid_response else R.string.generation_invalid_response
        is DomainError.Validation ->
            if (error.selectionNeedsRefresh()) R.string.unknown_selected_ingredient else R.string.generation_invalid_selection
        else -> if (catalog) R.string.catalog_load_error else R.string.generation_error
    }
