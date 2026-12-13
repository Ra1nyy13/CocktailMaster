package io.github.ra1nyy13.cocktailmaster.presentation.constructor

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.ingredient.IngredientAction
import io.github.ra1nyy13.cocktailmaster.domain.model.preparation.PreparationStep
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationScene
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationUiState
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.PreparationViewModel
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.ShakeStage
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.durationMillis
import io.github.ra1nyy13.cocktailmaster.presentation.preparation.glassFill
import io.github.ra1nyy13.cocktailmaster.presentation.recipe.quantityLabel
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.dialog.CocktailConfirmDialog
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback.ContentStatus
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Отображает текущий шаг и передаёт команды воспроизведения владельцу сценария. */
@Composable
internal fun PreparationScreen(
    state: PreparationUiState?,
    model: PreparationViewModel,
    onBack: () -> Unit,
    fromConstructor: Boolean,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = Layout.space24, vertical = Layout.space8),
        ) {
            val back = if (fromConstructor) R.string.back_to_constructor else R.string.recipe_back
            CocktailButton(stringResource(back), onBack, kind = ButtonKind.Text)
            when {
                state == null -> ContentState(ContentStatus.Loading, stringResource(R.string.recipe_details_loading))
                state.invalid -> ContentState(ContentStatus.Error, stringResource(R.string.preparation_invalid))
                state.finished -> Text(stringResource(R.string.shake_complete))
                else -> {
                    val shake = state.shake
                    if (shake != null) {
                        key(state.run, state.index) {
                            ShakeStage(state.recipe.name, shake, model::shakeOnScreen, model::skipShake, Modifier.weight(1f, fill = false))
                        }
                    } else {
                        OrdinaryPreparation(state, Modifier.weight(1f, fill = false))
                    }
                    CocktailButton(
                        stringResource(R.string.preparation_skip),
                        model::requestSkip,
                        Modifier.fillMaxWidth(),
                        kind = ButtonKind.Outline,
                    )
                }
            }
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

@Composable
private fun OrdinaryPreparation(
    state: PreparationUiState,
    modifier: Modifier,
) {
    val step = state.step ?: return
    val current = state.ingredient
    val progress =
        key(state.run, state.index) {
            val animated by animateFloatAsState(
                state.elapsedMillis.toFloat() / step.durationMillis(),
                tween(32),
                label = "preparation-progress",
            )
            animated
        }
    val fill = glassFill(state.steps, state.index, progress, state.recipe.ingredients.size)
    val action = (step as? PreparationStep.IngredientStep)?.action
    val visual: @Composable (Modifier) -> Unit = {
        PreparationScene(fill, it, action, step is PreparationStep.MixingStep, current?.name, progress)
    }
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 560.dp
        val compact = maxHeight < 320.dp
        Column(
            Modifier
                .widthIn(max = 960.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = Layout.space8),
            verticalArrangement = Arrangement.spacedBy(Layout.space12),
        ) {
            Text(stringResource(R.string.preparation_title), style = MaterialTheme.typography.headlineSmall)
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(Layout.space24)) {
                    visual(Modifier.weight(1f).heightIn(max = 244.dp))
                    StepDescription(state, Modifier.weight(1f))
                }
            } else {
                if (compact) StepDescription(state)
                visual(Modifier.fillMaxWidth().heightIn(max = 260.dp))
                if (!compact) StepDescription(state)
            }
        }
    }
}

@Composable
private fun StepDescription(
    state: PreparationUiState,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Layout.space4)) {
        Text(state.recipe.name, style = MaterialTheme.typography.labelLarge)
        Text(stringResource(R.string.preparation_step, state.index + 1, state.steps.size), style = MaterialTheme.typography.labelSmall)
        val current = state.ingredient
        val title =
            when ((state.step as? PreparationStep.IngredientStep)?.action) {
                IngredientAction.ADD -> R.string.preparation_add
                IngredientAction.SQUEEZE -> R.string.preparation_squeeze
                IngredientAction.MUDDLE -> R.string.preparation_muddle
                IngredientAction.SLICE -> R.string.preparation_slice
                null -> R.string.preparation_stir
            }
        Text(
            if (current ==
                null
            ) {
                stringResource(title)
            } else {
                stringResource(title, current.name)
            },
            style = MaterialTheme.typography.titleMedium,
        )
        if (current != null) Text(quantityLabel(current.quantity))
    }
}
