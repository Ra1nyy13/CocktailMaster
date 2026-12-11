package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.recipe.CocktailRecipe
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.ShakePhase
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.ShakeStage
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.ShakeUiState
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.RecipeSections
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Показывает рецепт и даёт запустить предусмотренный последовательностью этап встряхивания. */
@Composable
internal fun PreparationScreen(
    recipe: CocktailRecipe,
    onBack: () -> Unit,
    fromConstructor: Boolean,
    shake: ShakeUiState?,
    onStartShake: () -> Unit,
    onScreenShake: () -> Unit,
    onSkipShake: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = Layout.space24)
                .padding(top = Layout.space8),
        ) {
            val back = if (fromConstructor) R.string.back_to_constructor else R.string.recipe_back
            CocktailButton(stringResource(back), onBack, kind = ButtonKind.Outline)
            if (shake != null && shake.phase != ShakePhase.NotStarted) {
                ShakeStage(recipe.name, shake, onScreenShake, onSkipShake, Modifier.weight(1f))
            } else {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(vertical = Layout.space16),
                    verticalArrangement = Arrangement.spacedBy(Layout.space16),
                ) {
                    Text(recipe.name, style = MaterialTheme.typography.headlineSmall)
                    if (shake != null) {
                        CocktailButton(stringResource(R.string.shake_start), onStartShake)
                    }
                    RecipeSections(recipe)
                }
            }
        }
    }
}
