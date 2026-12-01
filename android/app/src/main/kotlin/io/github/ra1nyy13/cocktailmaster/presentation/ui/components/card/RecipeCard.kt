package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.illustration.RecipePlaceholder
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

/**
 * Показывает превью рецепта и передаёт нажатие вызывающему экрану.
 *
 * @param title Название рецепта.
 * @param description Краткое описание.
 * @param saved Управляет отметкой о сохранении.
 * @param onClick Обработчик нажатия карточки.
 * @param modifier Модификатор карточки.
 * @param image Слот изображения. По умолчанию показывает локальную заглушку.
 */
@Composable
fun RecipeCard(
    title: String,
    description: String,
    saved: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    image: @Composable () -> Unit = { RecipePlaceholder() },
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(Layout.space20), verticalArrangement = Arrangement.spacedBy(Layout.space8)) {
            image()
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (saved) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_check), null)
                    Text(stringResource(R.string.saved))
                }
            }
        }
    }
}
