package io.github.ra1nyy13.cocktailmaster.presentation.ui.illustration

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.LocalDarkTheme
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.LocalPalette

/** Локальная иллюстрация стакана для карточки без фотографии. */
@Composable
fun RecipePlaceholder(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(100.dp).background(LocalPalette.current.stage), contentAlignment = Alignment.Center) {
        Image(painterResource(if (LocalDarkTheme.current) R.drawable.recipe else R.drawable.recipe_light), null, Modifier.size(80.dp))
    }
}
