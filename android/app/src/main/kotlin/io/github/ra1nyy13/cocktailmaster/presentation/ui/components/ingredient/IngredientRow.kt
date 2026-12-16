package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.ingredient

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

// Показывает ингредиент с мерой или подписью об ее отсутствии.
//
// Параметр `name`. Название ингредиента.
// Параметр `measure`. Готовая строка с количеством и единицей измерения.
// Параметр `modifier`. Модификатор строки.
@Composable
fun IngredientRow(
    name: String,
    measure: String?,
    modifier: Modifier = Modifier,
) {
    Surface(modifier, shape = MaterialTheme.shapes.small) {
        Row(Modifier.fillMaxWidth().padding(Layout.space16), horizontalArrangement = Arrangement.spacedBy(Layout.space8)) {
            Text(name, Modifier.weight(1f))
            Text(
                measure?.takeIf {
                    it.isNotBlank()
                } ?: stringResource(
                    R.string.unknown_measure,
                ),
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.End,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
