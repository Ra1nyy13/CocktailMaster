package io.github.ra1nyy13.cocktailmaster.presentation.ui.illustration

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.LocalDarkTheme
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.LocalPalette

/**
 * Рисует декоративную лампу со световым потоком в тёмной теме.
 *
 * @param modifier Модификатор иллюстрации.
 */
@Composable
fun BarLamp(modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Box(modifier.aspectRatio(364f / 260f).background(palette.stage)) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(62f / 260f)
                .background(palette.counter),
        )
        Image(painterResource(if (LocalDarkTheme.current) R.drawable.lamp_dark else R.drawable.lamp_light), null, Modifier.fillMaxSize())
    }
}
