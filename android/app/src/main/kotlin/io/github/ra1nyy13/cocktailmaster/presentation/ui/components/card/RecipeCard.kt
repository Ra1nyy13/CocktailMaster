package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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

// Показывает превью рецепта и передает нажатие вызывающему экрану.
//
// Параметр `title`. Название рецепта.
// Параметр `description`. Краткое описание.
// Параметр `saved`. Управляет отметкой о сохранении.
// Параметр `onClick`. Обработчик нажатия карточки.
// Параметр `modifier`. Модификатор карточки.
// Параметр `horizontal`. Располагает миниатюру слева от подписей.
// Параметр `actionLabel`. Необязательная подпись действия открытия карточки.
// Параметр `image`. Слот изображения. По умолчанию показывает локальную заглушку.
@Composable
fun RecipeCard(
    title: String,
    description: String,
    saved: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    horizontal: Boolean = false,
    actionLabel: String? = null,
    image: @Composable () -> Unit = { RecipePlaceholder() },
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        if (horizontal) {
            Row(
                Modifier.fillMaxWidth().padding(Layout.space12),
                horizontalArrangement = Arrangement.spacedBy(Layout.space12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                image()
                RecipeCardLabels(title, description, saved, actionLabel, Modifier.weight(1f))
            }
        } else {
            Column(Modifier.padding(Layout.space20), verticalArrangement = Arrangement.spacedBy(Layout.space8)) {
                image()
                RecipeCardLabels(title, description, saved, actionLabel)
            }
        }
    }
}

@Composable
private fun RecipeCardLabels(
    title: String,
    description: String,
    saved: Boolean,
    actionLabel: String?,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Layout.space4)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (description.isNotBlank()) {
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (saved) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_check), null)
                Text(stringResource(R.string.saved))
            }
        }
        if (actionLabel != null) {
            Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        }
    }
}
