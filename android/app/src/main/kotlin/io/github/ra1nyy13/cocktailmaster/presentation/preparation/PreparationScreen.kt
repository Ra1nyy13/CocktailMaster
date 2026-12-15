package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.IngredientVisualRegistry
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.dialog.CocktailConfirmDialog
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentStatus

/** Отображает приготовление с возвратом к источнику и подтверждением полного пропуска. */
@Composable
internal fun PreparationScreen(
    state: PreparationUiState?,
    model: PreparationViewModel,
    onBack: () -> Unit,
    fromConstructor: Boolean,
    registry: IngredientVisualRegistry = remember { IngredientVisualRegistry() },
) {
    val back = if (fromConstructor) R.string.back_to_constructor else R.string.recipe_back
    Surface(color = MaterialTheme.colorScheme.background) {
        if (state == null) {
            ContentState(ContentStatus.Loading, stringResource(R.string.recipe_details_loading), Modifier.safeDrawingPadding())
        } else {
            PreparationPlayback(
                state,
                model,
                registry,
                Modifier.safeDrawingPadding(),
                header = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        PlaybackButton(back, onBack)
                        if (!state.invalid && !state.finished) PlaybackButton(R.string.preparation_skip, model::requestSkip)
                    }
                    Text(state.recipe.name, style = MaterialTheme.typography.labelLarge)
                },
            )
        }
    }
    if (state?.confirmSkip == true) {
        CocktailConfirmDialog(
            stringResource(R.string.preparation_skip_title),
            stringResource(R.string.preparation_skip_message),
            stringResource(R.string.preparation_skip_confirm),
            model::confirmSkip,
            model::cancelSkip,
            cancelText = stringResource(R.string.preparation_skip_cancel),
        )
    }
}
