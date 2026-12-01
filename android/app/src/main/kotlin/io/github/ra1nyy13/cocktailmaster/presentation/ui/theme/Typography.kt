package io.github.ra1nyy13.cocktailmaster.presentation.ui.theme

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.ra1nyy13.cocktailmaster.R

private val heading = FontFamily(Font(R.font.manrope_semibold, FontWeight.SemiBold))
private val body = FontFamily(Font(R.font.roboto_regular), Font(R.font.roboto_medium, FontWeight.Medium))

private fun style(
    family: FontFamily,
    weight: FontWeight,
    size: Int,
    line: Int,
) = TextStyle(fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = 0.sp)

private val screen = style(heading, FontWeight.SemiBold, 28, 36)
private val recipe = style(heading, FontWeight.SemiBold, 24, 32)
private val section = style(heading, FontWeight.SemiBold, 20, 28)
private val card = style(heading, FontWeight.SemiBold, 16, 24)
private val regular = style(body, FontWeight.Normal, 16, 24)
private val small = style(body, FontWeight.Normal, 14, 20)
private val action = style(body, FontWeight.Medium, 14, 20)
private val caption = style(body, FontWeight.Normal, 12, 16)
internal val CocktailTypography =
    Typography(
        displayLarge = screen,
        displayMedium = recipe,
        displaySmall = section,
        headlineLarge = screen,
        headlineMedium = recipe,
        headlineSmall = section,
        titleLarge = section,
        titleMedium = card,
        titleSmall = card,
        bodyLarge = regular,
        bodyMedium = small,
        bodySmall = caption,
        labelLarge = action,
        labelMedium = caption,
        labelSmall = caption,
    )
