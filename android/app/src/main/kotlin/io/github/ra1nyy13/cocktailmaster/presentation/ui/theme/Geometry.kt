package io.github.ra1nyy13.cocktailmaster.presentation.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Размеры и отступы библиотеки компонентов. */
internal object Layout {
    val space0 = 0.dp
    val space4 = 4.dp
    val space8 = 8.dp
    val space12 = 12.dp
    val space16 = 16.dp
    val space20 = 20.dp
    val space24 = 24.dp
    val space32 = 32.dp
    val space48 = 48.dp
    val space64 = 64.dp
    val touch = space48
    val button = 56.dp

    // Радиус капсулы обычной высоты сохраняет место для многострочной надписи.
    val buttonShape = RoundedCornerShape(button / 2)
    val border = 1.dp
    val focus = 2.dp
    val capsule = CircleShape
}

internal val CocktailShapes =
    Shapes(
        extraSmall = RoundedCornerShape(Layout.space12),
        small = RoundedCornerShape(Layout.space12),
        medium = RoundedCornerShape(Layout.space16),
        large = RoundedCornerShape(Layout.space24),
        extraLarge = RoundedCornerShape(Layout.space24),
    )
