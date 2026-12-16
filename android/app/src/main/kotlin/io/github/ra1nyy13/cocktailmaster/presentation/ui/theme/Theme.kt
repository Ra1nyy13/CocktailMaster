package io.github.ra1nyy13.cocktailmaster.presentation.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

internal val LocalPalette = staticCompositionLocalOf { DarkPalette }
internal val LocalDarkTheme = staticCompositionLocalOf { true }

// Применяет цвета, типографику и формы CocktailMaster к содержимому.
//
// Параметр `darkTheme`. Выбирает темный или светлый режим.
// Параметр `dynamicColor`. Разрешает системную палитру на Android 12 и новее.
// Параметр `content`. Содержимое темы.
@Composable
fun CocktailMasterTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val brand = if (darkTheme) DarkPalette else LightPalette
    val scheme =
        if (dynamicColor && Build.VERSION.SDK_INT >= 31) {
            if (darkTheme) dynamicDarkColorScheme(LocalContext.current) else dynamicLightColorScheme(LocalContext.current)
        } else {
            val base = if (darkTheme) darkColorScheme() else lightColorScheme()
            base.copy(
                primary = brand.primary,
                onPrimary = brand.onPrimary,
                primaryContainer = brand.selected,
                onPrimaryContainer = brand.onSelected,
                inversePrimary = if (darkTheme) LightPalette.primary else DarkPalette.primary,
                secondary = brand.secondary,
                onSecondary = brand.bg,
                secondaryContainer = brand.selected,
                onSecondaryContainer = brand.onSelected,
                tertiary = brand.success,
                onTertiary = brand.bg,
                tertiaryContainer = brand.successContainer,
                onTertiaryContainer = brand.success,
                background = brand.bg,
                onBackground = brand.text,
                surface = brand.surface,
                onSurface = brand.text,
                surfaceVariant = brand.surfaceRaised,
                onSurfaceVariant = brand.textSecondary,
                surfaceTint = brand.primary,
                inverseSurface = brand.text,
                inverseOnSurface = brand.bg,
                error = brand.error,
                onError = brand.bg,
                errorContainer = brand.errorContainer,
                onErrorContainer = brand.error,
                outline = brand.outline,
                outlineVariant = brand.divider,
                scrim = brand.text,
                surfaceBright = brand.surfaceRaised,
                surfaceDim = brand.bg,
                surfaceContainer = brand.surface,
                surfaceContainerLow = brand.surface,
                surfaceContainerHigh = brand.surfaceRaised,
                surfaceContainerHighest = brand.surfaceRaised,
                surfaceContainerLowest = brand.bg,
            )
        }
    val colors =
        if (dynamicColor &&
            Build.VERSION.SDK_INT >= 31
        ) {
            brand.copy(
                bg = scheme.background,
                surface = scheme.surface,
                surfaceRaised = scheme.surfaceContainerHigh,
                text = scheme.onSurface,
                textSecondary = scheme.onSurfaceVariant,
                primary = scheme.primary,
                onPrimary = scheme.onPrimary,
                primaryPressed = scheme.primaryContainer,
                secondary = scheme.secondary,
                outline = scheme.outline,
                divider = scheme.outlineVariant,
                error = scheme.error,
                errorContainer = scheme.errorContainer,
                selected = scheme.secondaryContainer,
                onSelected = scheme.onSecondaryContainer,
                disabled = scheme.surfaceContainerHighest,
                onDisabled = scheme.onSurfaceVariant,
                success = scheme.onTertiaryContainer,
                successContainer = scheme.tertiaryContainer,
            )
        } else {
            brand
        }
    CompositionLocalProvider(LocalPalette provides colors, LocalDarkTheme provides darkTheme) {
        MaterialTheme(colorScheme = scheme, typography = CocktailTypography, shapes = CocktailShapes, content = content)
    }
}

// Цвет подписи отключенного действия на соответствующем контейнере.
internal val disabledLabel
    @Composable get() = if (LocalPalette.current === LightPalette) LightPalette.textSecondary else LocalPalette.current.onDisabled
