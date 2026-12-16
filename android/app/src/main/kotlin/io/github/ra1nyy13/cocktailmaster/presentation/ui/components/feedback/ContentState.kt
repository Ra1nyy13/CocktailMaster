package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.components.button.CocktailButton
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout

// Варианты информационной карточки содержимого.
enum class ContentStatus { Loading, Empty, Error, Offline }

// Показывает состояние содержимого независимо от экрана и выполняемой операции.
//
// Параметр `status`. Определяет визуальный индикатор состояния.
// Параметр `title`. Краткий заголовок состояния.
// Параметр `modifier`. Модификатор карточки.
// Параметр `description`. Дополнительное пояснение или подсказка пользователю.
// Параметр `actionLabel`. Подпись необязательной кнопки. Кнопка показывается вместе с [onAction].
// Параметр `onAction`. Обработчик действия, заданного вызывающим экраном.
@Composable
fun ContentState(
    status: ContentStatus,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(modifier, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(Layout.space24), verticalArrangement = Arrangement.spacedBy(Layout.space8)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (description != null) {
                Text(description)
            }
            when (status) {
                ContentStatus.Loading -> CircularProgressIndicator()
                ContentStatus.Empty -> Unit
                ContentStatus.Error -> Icon(painterResource(R.drawable.ic_error), contentDescription = null)
                ContentStatus.Offline -> Icon(painterResource(R.drawable.ic_offline), contentDescription = null)
            }
            if (actionLabel != null && onAction != null) {
                CocktailButton(actionLabel, onAction)
            }
        }
    }
}
