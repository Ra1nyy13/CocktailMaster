package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.chip

import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.LocalPalette
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.disabledLabel

// Рисует фильтр и отмечает активный выбор галочкой.
//
// Параметр `label`. Видимая подпись фильтра.
// Параметр `selected`. Признак активного фильтра.
// Параметр `onClick`. Обработчик нажатия.
// Параметр `modifier`. Модификатор чипа.
// Параметр `enabled`. Доступность фильтра.
// Параметр `showCheck`. Показывает галочку вместе с цветом активного выбора.
@Composable
fun CocktailFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showCheck: Boolean = true,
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
        border = FilterChipDefaults.filterChipBorder(enabled, selected, borderColor = MaterialTheme.colorScheme.outline),
        colors =
            FilterChipDefaults.filterChipColors(
                disabledContainerColor = LocalPalette.current.disabled,
                disabledLabelColor = disabledLabel,
                disabledLeadingIconColor = disabledLabel,
            ),
        leadingIcon =
            if (selected && showCheck) {
                { Icon(painterResource(R.drawable.ic_check), null) }
            } else {
                null
            },
    )
}
