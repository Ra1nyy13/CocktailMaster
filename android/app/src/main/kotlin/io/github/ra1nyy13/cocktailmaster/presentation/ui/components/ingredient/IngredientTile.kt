package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.ingredient

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

// Показывает ингредиент и передает нажатие владельцу списка.
//
// Параметр `name`. Название ингредиента.
// Параметр `selected`. Признак выбора.
// Параметр `onClick`. Обработчик нажатия плитки.
// Параметр `modifier`. Модификатор плитки.
// Параметр `graphic`. Слот графики ингредиента.
// Параметр `enabled`. Разрешает переключение выбора в плитке.
// Параметр `compact`. Располагает отметку рядом с подписями для плотного справочника.
@Composable
fun IngredientTile(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    graphic: @Composable () -> Unit = {},
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) scheme.secondaryContainer else scheme.surface,
        contentColor = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
        border = if (selected) BorderStroke(Layout.focus, scheme.primary) else null,
    ) {
        Column(
            Modifier
                .selectable(
                    selected,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onClick = onClick,
                ).sizeIn(minWidth = Layout.touch, minHeight = Layout.touch)
                .padding(if (compact) Layout.space12 else Layout.space16),
            verticalArrangement = Arrangement.spacedBy(Layout.space8),
        ) {
            graphic()
            val label = stringResource(if (selected) R.string.selected_label else R.string.ingredient_add)
            if (compact) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Layout.space8)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Layout.space4)) {
                        Text(name)
                        Text(label, style = MaterialTheme.typography.labelSmall)
                    }
                    if (selected) Icon(painterResource(R.drawable.ic_check), null)
                }
            } else {
                Text(name)
                if (selected) Icon(painterResource(R.drawable.ic_check), null)
                Text(label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
