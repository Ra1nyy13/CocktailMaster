package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

// Разделы основной панели приложения.
enum class MainDestination(
    internal val label: Int,
    internal val icon: Int,
) {
    Constructor(R.string.constructor_label, R.drawable.ic_constructor),
    Catalog(R.string.catalog, R.drawable.ic_catalog),
    Favorites(R.string.favorites, R.drawable.ic_favorites),
}

// Рисует один раздел в горизонтальном ряду нижней панели.
//
// Параметр `destination`. Раздел, определяющий подпись и иконку.
// Параметр `selected`. Признак текущего раздела.
// Параметр `onClick`. Обработчик выбора раздела.
// Параметр `modifier`. Модификатор элемента.
@Composable
fun RowScope.CocktailNavigationItem(
    destination: MainDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBarItem(selected, onClick, modifier = modifier, icon = {
        Icon(painterResource(destination.icon), null)
    }, label = { Text(stringResource(destination.label)) })
}

// Показывает три раздела в нижней панели. Если подписи не помещаются в ряд, располагает разделы вертикально.
//
// Параметр `selected`. Активный раздел.
// Параметр `onSelect`. Обработчик выбора раздела.
// Параметр `modifier`. Модификатор панели.
@Composable
fun CocktailBottomNavigation(
    selected: MainDestination,
    onSelect: (MainDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.labelMedium
    val measurer = rememberTextMeasurer()
    val destinations = MainDestination.entries
    Surface(modifier, color = scheme.surface) {
        BoxWithConstraints(Modifier.fillMaxWidth().windowInsetsPadding(NavigationBarDefaults.windowInsets)) {
            // Material 3 оставляет 8 dp между соседними элементами одинаковой ширины.
            val slotWidth = (maxWidth - Layout.space8 * (destinations.size - 1)) / destinations.size
            val slotWidthPx = with(LocalDensity.current) { slotWidth.roundToPx() }
            val fitsInRow =
                destinations.all { destination ->
                    val width = measurer.measure(stringResource(destination.label), style, softWrap = false).size.width
                    width < slotWidthPx && slotWidth >= Layout.touch
                }
            if (fitsInRow) {
                NavigationBar(containerColor = scheme.surface, windowInsets = WindowInsets()) {
                    destinations.forEach { destination ->
                        CocktailNavigationItem(destination, destination == selected, { onSelect(destination) })
                    }
                }
            } else {
                Column(Modifier.selectableGroup()) {
                    destinations.forEach { destination ->
                        val active = destination == selected
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = Layout.touch)
                                .selectable(selected = active, role = Role.Tab, onClick = { onSelect(destination) })
                                .padding(horizontal = Layout.space12, vertical = Layout.space4),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val indicator = if (active) scheme.secondaryContainer else scheme.surface
                            val iconColor = if (active) scheme.onSecondaryContainer else scheme.onSurfaceVariant
                            Box(
                                Modifier.size(Layout.space64, Layout.space32).background(indicator, Layout.capsule),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(painterResource(destination.icon), contentDescription = null, tint = iconColor)
                            }
                            Text(
                                stringResource(destination.label),
                                modifier = Modifier.padding(start = Layout.space8),
                                style = style,
                                color = if (active) scheme.secondary else scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
