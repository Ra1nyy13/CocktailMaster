package io.github.ra1nyy13.cocktailmaster.presentation.ui.components.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.ra1nyy13.cocktailmaster.R
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.Layout
import io.github.ra1nyy13.cocktailmaster.presentation.ui.theme.LocalPalette

// Показывает краткое сообщение об успехе или ошибке.
//
// Параметр `message`. Текст сообщения.
// Параметр `isError`. Переключает оформление на вариант ошибки.
// Параметр `modifier`. Модификатор Snackbar.
// Параметр `action`. Необязательный слот действия. Для собственного цвета используйте контрастную пару контейнера.
@Composable
fun CocktailSnackbar(
    message: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null,
) {
    val palette = LocalPalette.current
    val scheme = MaterialTheme.colorScheme
    val foreground = if (isError) scheme.onErrorContainer else palette.success
    Snackbar(
        modifier =
            modifier.semantics {
                liveRegion = LiveRegionMode.Polite
            },
        action = action,
        shape = MaterialTheme.shapes.small,
        containerColor = if (isError) scheme.errorContainer else palette.successContainer,
        contentColor = foreground,
        actionContentColor = foreground,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Layout.space8), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(if (isError) R.drawable.ic_error else R.drawable.ic_success),
                stringResource(if (isError) R.string.error_label else R.string.success_label),
            )
            Text(message)
        }
    }
}
