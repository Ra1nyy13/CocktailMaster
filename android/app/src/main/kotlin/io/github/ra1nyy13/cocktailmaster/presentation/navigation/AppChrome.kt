package io.github.ra1nyy13.cocktailmaster.presentation.navigation

import android.content.res.Configuration
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.domain.model.settings.AppSettings
import io.github.ra1nyy13.cocktailmaster.presentation.SettingsUiState
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.ButtonKind
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.CocktailBottomNavigation
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.CocktailBrand
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation.MainDestination
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

internal data class AppearanceActions(
    val toggleTheme: () -> Unit,
    val toggleColors: () -> Unit,
    val retryRead: () -> Unit,
)

private enum class NavigationLayout { Bottom, Menu, Rail }

/** Определяет, где рисуется панель: вместе с экраном или поверх анимируемых вкладок. */
internal enum class SectionChrome { Inline, Reserved, Overlay }

@Composable
internal fun usesWideLayout(): Boolean {
    val config = LocalConfiguration.current
    val width =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.width
                .toDp()
        }
    return config.orientation == Configuration.ORIENTATION_LANDSCAPE || width >= 600.dp
}

/** Применяет общий каркас раздела и сохраняет измерения панелей при анимации вкладок. */
@Composable
internal fun PrimarySection(
    current: MainDestination,
    settings: SettingsUiState,
    appearance: AppearanceActions,
    onSection: (MainDestination) -> Unit,
    showNavigation: Boolean = true,
    @StringRes sectionTitle: Int? = null,
    onBack: (() -> Unit)? = null,
    @StringRes wideBackTitle: Int? = null,
    hideBottomNavigationForIme: Boolean = false,
    chrome: SectionChrome = SectionChrome.Inline,
    content: @Composable () -> Unit,
) {
    val config = LocalConfiguration.current
    val width =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.width
                .toDp()
        }
    val layout =
        when {
            config.smallestScreenWidthDp >= 600 && width >= 600.dp -> NavigationLayout.Rail
            config.orientation == Configuration.ORIENTATION_LANDSCAPE -> NavigationLayout.Menu
            else -> NavigationLayout.Bottom
        }
    val activeState by LocalLifecycleOwner.current.lifecycle.currentStateFlow
        .collectAsState()
    val reserved = chrome == SectionChrome.Reserved || (chrome == SectionChrome.Inline && activeState != Lifecycle.State.RESUMED)
    val scheme = MaterialTheme.colorScheme
    val frame = if (chrome == SectionChrome.Overlay) Modifier else Modifier.background(scheme.background)
    CompositionLocalProvider(LocalContentColor provides scheme.onBackground) {
        Row(frame.fillMaxSize().safeDrawingPadding()) {
            if (showNavigation && layout == NavigationLayout.Rail) {
                NavigationRail(windowInsets = WindowInsets()) {
                    val destinations = if (reserved) emptyList() else MainDestination.entries
                    destinations.forEach { destination ->
                        NavigationRailItem(
                            selected = current == destination,
                            onClick = { onSection(destination) },
                            icon = { Icon(painterResource(destination.icon), null) },
                            label = { Text(stringResource(destination.label)) },
                        )
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(scheme.background)
                            .padding(horizontal = Layout.space24)
                            .heightIn(min = if (layout == NavigationLayout.Menu) Layout.button else Layout.space64),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!reserved && onBack != null) {
                        val back = stringResource(R.string.recipe_back)
                        if (wideBackTitle != null && usesWideLayout()) {
                            TextButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = back }) {
                                Icon(painterResource(R.drawable.ic_back), null, Modifier.padding(end = Layout.space8))
                                Text(stringResource(wideBackTitle))
                            }
                        } else {
                            TextButton(onClick = onBack) { Text(back) }
                        }
                    } else if (!reserved) {
                        val wideTitle = sectionTitle?.takeIf { usesWideLayout() }
                        if (wideTitle == null) {
                            CocktailBrand(Modifier.weight(1f, fill = false))
                        } else {
                            Text(stringResource(wideTitle), color = scheme.primary, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    if (showNavigation && !reserved) {
                        AppearanceMenu(layout, current, settings, appearance, onSection)
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                val imeVisible = hideBottomNavigationForIme && WindowInsets.ime.getBottom(LocalDensity.current) > 0
                if (showNavigation && layout == NavigationLayout.Bottom && !imeVisible) {
                    CocktailBottomNavigation(current, onSection, reserved = reserved)
                }
            }
        }
    }
}

@Composable
private fun AppearanceMenu(
    layout: NavigationLayout,
    current: MainDestination,
    state: SettingsUiState,
    actions: AppearanceActions,
    onSection: (MainDestination) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val windowHeight =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.height
                .toDp()
        }
    val maxHeight = (windowHeight - Layout.space64).coerceAtLeast(Layout.touch)
    Box {
        if (layout == NavigationLayout.Menu) {
            CocktailButton(stringResource(R.string.sections), { expanded = true }, kind = ButtonKind.Outline)
        } else {
            IconButton(onClick = { expanded = true }) {
                Icon(painterResource(R.drawable.ic_appearance_menu), stringResource(R.string.appearance))
            }
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = maxHeight)) {
            if (layout == NavigationLayout.Menu) {
                MainDestination.entries.forEach { destination ->
                    DropdownMenuItem(
                        text = { Text(stringResource(destination.label)) },
                        onClick = {
                            expanded = false
                            onSection(destination)
                        },
                        modifier =
                            if (current == destination) {
                                Modifier.background(MaterialTheme.colorScheme.secondaryContainer)
                            } else {
                                Modifier
                            },
                    )
                }
                HorizontalDivider()
            }
            Text(
                stringResource(R.string.appearance),
                Modifier.padding(Layout.space12),
                style = MaterialTheme.typography.titleSmall,
            )
            val settings = state.settings ?: AppSettings()
            SettingItem(R.string.dark_theme, settings.darkTheme, state.canChange, actions.toggleTheme)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SettingItem(R.string.dynamic_colors, settings.dynamicColors, state.canChange, actions.toggleColors)
            }
            if (state.readError != null || state.writeError != null) {
                val message = if (state.readError != null) R.string.settings_read_error else R.string.settings_write_error
                Text(stringResource(message), Modifier.padding(Layout.space12), color = MaterialTheme.colorScheme.error)
            }
            if (state.readError != null) {
                DropdownMenuItem(text = { Text(stringResource(R.string.retry)) }, onClick = actions.retryRead)
            }
        }
    }
}

@Composable
private fun SettingItem(
    label: Int,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        trailingIcon = { Switch(checked, onCheckedChange = null, enabled = enabled) },
        modifier =
            Modifier.semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            },
        enabled = enabled,
        onClick = onToggle,
    )
}
