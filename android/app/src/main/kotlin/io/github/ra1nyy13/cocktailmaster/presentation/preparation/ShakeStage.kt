package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Отображает прогресс смешивания и доступные альтернативы датчику. */
@Composable
internal fun ShakeStage(
    state: ShakeUiState,
    onScreenShake: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
) {
    val progress by animateFloatAsState(state.count / REQUIRED_SHAKES.toFloat(), tween(180), label = "shake-progress")
    val description = stringResource(R.string.shake_progress, state.count, REQUIRED_SHAKES)
    val mixing = state.phase == ShakePhase.OnScreen
    val complete = state.phase == ShakePhase.Complete
    val message =
        when {
            complete -> R.string.shake_complete
            mixing -> R.string.shake_screen_active
            state.sensorFailure != null -> R.string.shake_sensor_unavailable
            else -> R.string.shake_sensor_hint
        }

    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(Layout.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(message),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(Layout.space8)
                    .semantics { stateDescription = description },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Text(description, style = MaterialTheme.typography.labelMedium)
        CocktailButton(
            stringResource(if (mixing) R.string.shake_screen_working else R.string.shake_screen_action),
            onScreenShake,
            Modifier.fillMaxWidth(),
            enabled = enabled && state.phase == ShakePhase.Listening,
        )
        CocktailButton(
            stringResource(R.string.shake_skip),
            onSkip,
            Modifier.fillMaxWidth(),
            kind = ButtonKind.Outline,
            enabled = enabled && !complete,
        )
    }
}
