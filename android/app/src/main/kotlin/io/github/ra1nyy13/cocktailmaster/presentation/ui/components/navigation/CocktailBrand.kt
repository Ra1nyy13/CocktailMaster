package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.LocalDarkTheme

/** Показывает фирменный знак с исходными пропорциями и палитрой текущей темы. */
@Composable
internal fun CocktailBrand(modifier: Modifier = Modifier) {
    val drawable = if (LocalDarkTheme.current) R.drawable.art_brand_logo_dark else R.drawable.art_brand_logo_light
    Image(
        painterResource(drawable),
        contentDescription = stringResource(R.string.app_name),
        modifier = modifier.height(40.dp),
        contentScale = ContentScale.Fit,
    )
}
