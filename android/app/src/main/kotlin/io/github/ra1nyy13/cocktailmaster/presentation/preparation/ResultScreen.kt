package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.visual.WorkbenchStillLife
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.CocktailSnackbar
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Отображает итог приготовления и действия в пределах той же сессии. */
@Composable
internal fun ResultScreen(
    recipe: CocktailRecipe,
    state: ResultSaveState,
    save: () -> Unit,
    repeat: () -> Unit,
    details: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 600.dp
        val compact = maxHeight < 560.dp
        Column(
            Modifier
                .widthIn(max = 960.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Layout.space24, vertical = Layout.space12),
            verticalArrangement = Arrangement.spacedBy(Layout.space12),
        ) {
            Text(stringResource(R.string.result_title), style = MaterialTheme.typography.headlineSmall)
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(Layout.space24)) {
                    ResultArtwork(Modifier.weight(1f).heightIn(max = 260.dp))
                    ResultActions(recipe, state, save, repeat, details, Modifier.weight(1.15f))
                }
            } else {
                val sceneWidth = if (compact) 208.dp else 364.dp
                ResultArtwork(Modifier.align(Alignment.CenterHorizontally).widthIn(max = sceneWidth).fillMaxWidth())
                ResultActions(recipe, state, save, repeat, details, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ResultArtwork(modifier: Modifier) {
    WorkbenchStillLife(modifier, drinkColor = Color(0xFFCAB186))
}

@Composable
private fun ResultActions(
    recipe: CocktailRecipe,
    state: ResultSaveState,
    save: () -> Unit,
    repeat: () -> Unit,
    details: () -> Unit,
    modifier: Modifier,
) {
    val writing = state == ResultSaveState.Saving
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Layout.space8)) {
        Text(recipe.name, style = MaterialTheme.typography.titleLarge)
        Text(recipe.ingredients.joinToString(" · ") { it.name }, style = MaterialTheme.typography.bodyMedium)
        val label =
            when (state) {
                ResultSaveState.NotSaved -> R.string.result_save
                ResultSaveState.Saving -> R.string.recipe_saving
                ResultSaveState.Saved -> R.string.saved
                is ResultSaveState.Error -> R.string.result_retry_save
            }
        CocktailButton(stringResource(label), save, Modifier.fillMaxWidth(), enabled = !writing && state != ResultSaveState.Saved)
        if (state is ResultSaveState.Error) {
            CocktailSnackbar(stringResource(R.string.recipe_save_error), true, Modifier.fillMaxWidth())
        }
        CocktailButton(
            stringResource(R.string.result_repeat),
            repeat,
            Modifier.fillMaxWidth(),
            kind = ButtonKind.Outline,
            enabled = !writing,
        )
        CocktailButton(stringResource(R.string.result_details), details, kind = ButtonKind.Text, enabled = !writing)
    }
}
