package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.chip

import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/** Капсульный фильтр с отметкой активного выбора. */
@Composable
fun CocktailFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FilterChip(
        selected,
        onClick,
        label = {
            Text(label)
        },
        modifier = modifier.sizeIn(minWidth = Layout.touch, minHeight = Layout.touch),
        enabled = enabled,
        shape = Layout.capsule,
        leadingIcon =
            if (selected) {
                { Icon(painterResource(R.drawable.ic_check), null) }
            } else {
                null
            },
    )
}
