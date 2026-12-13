package io.github.ra1nyy13.cocktailmaster.presentation.preparation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Отображает встряхивание и передаёт действия владельцу прогресса. */
@Composable
internal fun ShakeStage(
    recipeName: String,
    state: ShakeUiState,
    onScreenShake: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    showIllustration: Boolean = true,
    controlsEnabled: Boolean = true,
) {
    if (!showIllustration) {
        ShakeControls(state, onScreenShake, onSkip, modifier, controlsEnabled)
        return
    }
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 560.dp
        val compact = maxHeight < 480.dp
        val illustrationHeight = if (compact) 136.dp else 228.dp
        Column(
            Modifier
                .widthIn(max = 920.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = if (compact) Layout.space8 else Layout.space24),
            verticalArrangement = Arrangement.spacedBy(Layout.space16),
        ) {
            if (wide) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Layout.space24),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ShakeIllustration(recipeName, state, illustrationHeight, Modifier.weight(1f))
                    ShakeControls(state, onScreenShake, onSkip, Modifier.weight(1.25f), controlsEnabled)
                }
            } else {
                ShakeIllustration(recipeName, state, illustrationHeight, Modifier.fillMaxWidth())
                ShakeControls(state, onScreenShake, onSkip, Modifier.fillMaxWidth(), controlsEnabled)
            }
        }
    }
}

@Composable
private fun ShakeIllustration(
    recipeName: String,
    state: ShakeUiState,
    height: Dp,
    modifier: Modifier,
) {
    val tilt = remember { Animatable(0f) }
    LaunchedEffect(state.phase, state.count) {
        if (state.phase == ShakePhase.OnScreen || (state.phase == ShakePhase.Listening && state.count > 0)) {
            tilt.animateTo(10f, tween(65))
            tilt.animateTo(-10f, tween(90))
            tilt.animateTo(0f, tween(65))
        } else {
            tilt.snapTo(0f)
        }
    }
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Layout.space4),
    ) {
        Text(
            stringResource(R.string.shake_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(recipeName, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        Surface(
            Modifier.fillMaxWidth().height(height),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    painterResource(R.drawable.art_bar_bottle),
                    null,
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxHeight(0.63f)
                        .padding(Layout.space12)
                        .alpha(0.32f),
                )
                Image(
                    painterResource(R.drawable.art_bar_citrus),
                    null,
                    Modifier
                        .align(Alignment.BottomEnd)
                        .fillMaxHeight(0.46f)
                        .padding(Layout.space12)
                        .alpha(0.32f),
                )
                Image(
                    painterResource(R.drawable.art_shaker),
                    null,
                    Modifier.fillMaxHeight().padding(Layout.space8).rotate(tilt.value),
                )
            }
        }
    }
}

@Composable
private fun ShakeControls(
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
