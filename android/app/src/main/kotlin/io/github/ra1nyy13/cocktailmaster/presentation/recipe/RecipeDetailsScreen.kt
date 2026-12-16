package io.github.ra1nyy13.cocktailmaster.presentation.recipe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.RecipeSource
import io.github.ra1nyy13.cocktailmaster.presentation.constructor.Message
import io.github.ra1nyy13.cocktailmaster.presentation.navigation.usesWideLayout
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.dialog.CocktailConfirmDialog
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.CocktailSnackbar
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentStatus
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

internal const val RECIPE_DETAILS_TAG = "recipe-details"

internal data class RecipeDetailsActions(
    val retryRead: () -> Unit,
    val retryLocalCopy: () -> Unit,
    val save: () -> Unit,
    val delete: () -> Unit,
    val confirmDelete: () -> Unit,
    val cancelDelete: () -> Unit,
    val edit: (String) -> Unit,
    val prepare: (RecipeDetails) -> Unit,
)

/** Использует общий макет оригинала и локального снимка с действиями по источнику. */
@Composable
internal fun RecipeDetailsScreen(
    state: RecipeDetailsUiState,
    actions: RecipeDetailsActions,
) {
    val wide = usesWideLayout()
    val content = (state.load as? LoadState.Content)?.value
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val imageHeight = if (wide) (maxHeight - Layout.space64).coerceAtLeast(Layout.space64) else Dp.Infinity
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag(RECIPE_DETAILS_TAG)
                    .padding(horizontal = Layout.space24, vertical = Layout.space12),
                verticalArrangement = Arrangement.spacedBy(Layout.space12),
            ) {
                when (val load = state.load) {
                    LoadState.Loading ->
                        ContentState(ContentStatus.Loading, stringResource(R.string.recipe_details_loading), Modifier.fillMaxWidth())
                    LoadState.Empty ->
                        ContentState(
                            ContentStatus.Empty,
                            stringResource(R.string.recipe_details_missing),
                            Modifier.fillMaxWidth(),
                            actionLabel = stringResource(R.string.retry),
                            onAction = actions.retryRead,
                        )
                    is LoadState.Error -> RecipeLoadError(load.cause, R.string.recipe_details_error, actions.retryRead, load.retry)
                    is LoadState.Content -> DetailsBody(load.value, state, actions, wide, imageHeight)
                }
            }
        }
        if (content != null) {
            if (state.operationError != null) {
                val error = if (content is RecipeDetails.External) R.string.recipe_save_error else R.string.recipe_delete_error
                CocktailSnackbar(
                    stringResource(error),
                    isError = true,
                    Modifier.fillMaxWidth().padding(horizontal = Layout.space24),
                )
            }
            CocktailButton(
                stringResource(R.string.recipe_prepare),
                { actions.prepare(content) },
                Modifier.fillMaxWidth().padding(horizontal = Layout.space24, vertical = Layout.space8),
                enabled = !state.writing && !state.deleted,
            )
        }
    }
    if (state.confirmDelete) {
        CocktailConfirmDialog(
            stringResource(R.string.recipe_delete_title),
            stringResource(R.string.recipe_delete_hint),
            stringResource(R.string.recipe_delete_confirm),
            actions.confirmDelete,
            actions.cancelDelete,
        )
    }
}

@Composable
private fun DetailsBody(
    details: RecipeDetails,
    state: RecipeDetailsUiState,
    actions: RecipeDetailsActions,
    wide: Boolean,
    imageHeight: Dp,
) {
    if (state.writing) {
        Message(if (details is RecipeDetails.External) R.string.recipe_saving else R.string.recipe_deleting)
    }
    if (wide) {
        Row(horizontalArrangement = Arrangement.spacedBy(Layout.space16)) {
            Column(Modifier.weight(0.45f), verticalArrangement = Arrangement.spacedBy(Layout.space12)) {
                RecipeHeading(details, imageHeight)
            }
            Column(Modifier.weight(0.55f), verticalArrangement = Arrangement.spacedBy(Layout.space12)) {
                DetailsTextAndActions(details, state, actions)
            }
        }
    } else {
        RecipeHeading(details, imageHeight)
        DetailsTextAndActions(details, state, actions)
    }
}

@Composable
private fun RecipeHeading(
    details: RecipeDetails,
    imageHeight: Dp,
) {
    Text(details.recipe.name, style = MaterialTheme.typography.headlineSmall)
    RecipeImage(
        details.recipe.imageUrl,
        cacheOnly = details is RecipeDetails.Saved,
        Modifier.heightIn(max = imageHeight).aspectRatio(364f / 260f),
    )
}

@Composable
private fun DetailsTextAndActions(
    details: RecipeDetails,
    state: RecipeDetailsUiState,
    actions: RecipeDetailsActions,
) {
    val sourceLabel =
        when (details) {
            is RecipeDetails.External -> R.string.recipe_external_source
            is RecipeDetails.Saved -> R.string.recipe_local_source
            is RecipeDetails.Temporary ->
                if (details.recipe.source ==
                    RecipeSource.THECOCKTAILDB
                ) {
                    R.string.recipe_external_source
                } else {
                    R.string.recipe_generated_source
                }
        }
    Text(stringResource(sourceLabel), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
    RecipeSections(details.recipe)
    when (details) {
        is RecipeDetails.External -> {
            val label =
                when (state.localCopy) {
                    LocalCopy.Checking -> R.string.recipe_copy_check
                    LocalCopy.Exists -> R.string.saved
                    LocalCopy.Missing -> if (state.operationError == null) R.string.recipe_save else R.string.retry
                    is LocalCopy.Failed -> R.string.retry
                }
            val failedLookup = state.localCopy is LocalCopy.Failed
            if (failedLookup) Message(R.string.favorites_read_error, important = true)
            CocktailButton(
                stringResource(label),
                if (failedLookup) actions.retryLocalCopy else actions.save,
                Modifier.fillMaxWidth(),
                kind = ButtonKind.Outline,
                enabled = !state.writing && (state.localCopy == LocalCopy.Missing || failedLookup),
            )
        }
        is RecipeDetails.Temporary -> {
            if (details.canEdit) {
                TextButton(onClick = { actions.edit(details.recipe.id) }) { Text(stringResource(R.string.recipe_edit)) }
            }
        }
        is RecipeDetails.Saved -> {
            Row {
                TextButton(onClick = { actions.edit(details.recipe.id) }, enabled = !state.writing && !state.deleted) {
                    Text(stringResource(R.string.recipe_edit))
                }
                TextButton(onClick = actions.delete, enabled = !state.writing && !state.deleted) {
                    Text(stringResource(R.string.recipe_delete))
                }
            }
        }
    }
}
