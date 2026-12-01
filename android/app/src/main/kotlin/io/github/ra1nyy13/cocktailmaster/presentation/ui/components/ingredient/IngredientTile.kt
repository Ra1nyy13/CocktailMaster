package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.ingredient

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/**
 * Показывает ингредиент и передаёт нажатие владельцу списка.
 *
 * @param name Название ингредиента.
 * @param selected Признак выбора.
 * @param onClick Обработчик нажатия плитки.
 * @param modifier Модификатор плитки.
 * @param graphic Слот графики ингредиента.
 */
@Composable
fun IngredientTile(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    graphic: @Composable () -> Unit = {},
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
                    role = Role.Checkbox,
                    onClick = onClick,
                ).sizeIn(minWidth = Layout.touch, minHeight = Layout.touch)
                .padding(Layout.space16),
            verticalArrangement = Arrangement.spacedBy(Layout.space8),
        ) {
            graphic()
            Text(name)
            if (selected) Icon(painterResource(R.drawable.ic_check), null)
            Text(
                stringResource(if (selected) R.string.selected_label else R.string.ingredient_add),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
