package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.navigation

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.ra1nyy13.cocktailmaster.R

/** Разделы основной панели приложения. */
enum class MainDestination(
    internal val label: Int,
    internal val icon: Int,
) {
    Constructor(R.string.constructor_label, R.drawable.ic_constructor),
    Catalog(R.string.catalog, R.drawable.ic_catalog),
    Favorites(R.string.favorites, R.drawable.ic_favorites),
}

/** Рисует один раздел с индикатором выбора и передаёт действие родителю. */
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

/** Нижняя панель из трёх разделов с внешним управлением выбором. */
@Composable
fun CocktailBottomNavigation(
    selected: MainDestination,
    onSelect: (MainDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(modifier = modifier, containerColor = MaterialTheme.colorScheme.surface) {
        MainDestination.entries.forEach { destination ->
            CocktailNavigationItem(destination, destination == selected, { onSelect(destination) })
        }
    }
}
